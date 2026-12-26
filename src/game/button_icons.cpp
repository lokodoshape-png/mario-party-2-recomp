// The game's pictures of buttons (a message's A, a board's prompts, Practice's R) as those of the controller in the
// player's hands: an Xbox, a PlayStation or a Switch one's, or the keyboard's keys, by what the player has bound to each.
//
// The pictures are a texture pack beside the program, assets/hd_buttons.rtz, and assets/button_icons.txt lists the game's:
// a texture's hash and the N64's button on each line. No build of the repo has them, as with the other packs
// (src/main/main.cpp). The pack has each one's own hash, for the N64's button, and, for each button of each kind of
// controller, that hash with the button's number times a constant in it (glyph_of, variant_of).
//
// Whose controller it is, mp_button_icons_frame picks each game frame (us.toml's hook in the main loop). On a board it is
// the player's whose turn it is, or player 1's in the computer's turn. Elsewhere everyone looks at one picture: with
// different controllers in play, each one's buttons show in turn, a second and a half each. A touch screen's pad
// (Android's) has the N64's own names, and shows them.

#include <algorithm>
#include <array>
#include <fstream>
#include <string>
#include <unordered_map>
#include <vector>

#include "librecomp/helpers.hpp"
#include "recompinput/input_state.h"
#include "recompinput/profiles.h"
#include "recompui/renderer.h"
#include "util/file.h"

namespace {

using recompinput::GameInput;

constexpr std::array<std::pair<const char*, GameInput>, 10> buttons{ {
    { "A", GameInput::A }, { "B", GameInput::B }, { "Z", GameInput::Z }, { "L", GameInput::L }, { "R", GameInput::R },
    { "START", GameInput::START }, { "C_UP", GameInput::C_UP }, { "C_DOWN", GameInput::C_DOWN },
    { "C_LEFT", GameInput::C_LEFT }, { "C_RIGHT", GameInput::C_RIGHT },
} };
using Glyphs = std::array<int, buttons.size()>; // 0: the N64's own

struct Icon {
    uint64_t hash;
    size_t button;
};

constexpr int XBOX = 1, PLAYSTATION = 2, SWITCH = 3, KEYBOARD = 4;

constexpr gpr overlay = (gpr)(int32_t)0x800FA63C;
constexpr gpr current_player = (gpr)(int32_t)0x800F93C6;
constexpr gpr players = (gpr)(int32_t)0x800FD2C0;
constexpr int player_size = 0x34, player_port = 0x03, player_flags = 0x06;
constexpr int first_board = 0x3E, last_board = 0x4D;
constexpr int frames_each = 45; // a game frame is two or more of the console's 60 a second

const std::vector<Icon>& icons() {
    static const std::vector<Icon> list = [] {
        std::vector<Icon> list;
        std::ifstream file(recompui::file::get_asset_path("button_icons.txt"));
        std::string hash, name;
        while (file >> hash >> name) {
            for (size_t i = 0; i < buttons.size(); i++) {
                if (name == buttons[i].first) {
                    list.push_back({ std::stoull(hash, nullptr, 16), i });
                }
            }
        }
        return list;
    }();
    return list;
}

int family_of(const recompinput::PortDevice& device) {
    if (device.keyboard) {
        return KEYBOARD;
    }
    switch (device.type) {
        case SDL_CONTROLLER_TYPE_VIRTUAL:
            return 0;
        case SDL_CONTROLLER_TYPE_PS3:
        case SDL_CONTROLLER_TYPE_PS4:
        case SDL_CONTROLLER_TYPE_PS5:
            return PLAYSTATION;
        case SDL_CONTROLLER_TYPE_NINTENDO_SWITCH_PRO:
        case SDL_CONTROLLER_TYPE_NINTENDO_SWITCH_JOYCON_LEFT:
        case SDL_CONTROLLER_TYPE_NINTENDO_SWITCH_JOYCON_RIGHT:
        case SDL_CONTROLLER_TYPE_NINTENDO_SWITCH_JOYCON_PAIR:
            return SWITCH;
        default:
            return XBOX;
    }
}

// The kind of controller and its button: a digital one by SDL's number, half a stick's axis from 32 on (its negative
// half, then its positive), the triggers at 40 and 41, a key by its scancode.
int glyph_of(int family, const recompinput::InputField& field) {
    switch (field.input_type) {
        case recompinput::InputType::Keyboard:
            return family == KEYBOARD && field.input_id < 256 ? family << 8 | field.input_id : 0;
        case recompinput::InputType::ControllerDigital:
            return family != KEYBOARD ? family << 8 | field.input_id : 0;
        case recompinput::InputType::ControllerAnalog: {
            int axis = std::abs(field.input_id) - 1;
            int half = axis >= SDL_CONTROLLER_AXIS_TRIGGERLEFT ? 40 + axis - SDL_CONTROLLER_AXIS_TRIGGERLEFT : 32 + axis * 2 + (field.input_id > 0);
            return family != KEYBOARD ? family << 8 | half : 0;
        }
        default:
            return 0;
    }
}

uint64_t variant_of(uint64_t hash, int glyph) {
    return hash ^ ((uint64_t)glyph * 0x9E3779B97F4A7C15ull);
}

Glyphs glyphs_of_port(int port) {
    Glyphs glyphs{};
    recompinput::PortDevice device = recompinput::get_port_device(port);
    int family = family_of(device);
    if (family == 0 || device.profile_index < 0) {
        return glyphs;
    }
    for (size_t i = 0; i < buttons.size(); i++) {
        for (size_t binding = 0; binding < recompinput::num_bindings_per_input && glyphs[i] == 0; binding++) {
            glyphs[i] = glyph_of(family, recompinput::profiles::get_input_binding(device.profile_index, buttons[i].second, binding));
        }
    }
    return glyphs;
}

}

extern "C" void mp_button_icons_frame(uint8_t* rdram) {
    if (icons().empty()) {
        return;
    }
    static uint32_t frame = 0;
    frame++;

    auto human = [&](int player) { return (MEM_H(player * player_size + player_flags, players) & 1) == 0; };
    auto port_of = [&](int player) { return MEM_BU(player * player_size + player_port, players) & 3; };
    int port = 0;
    int now = MEM_W(0, overlay);
    int turn = MEM_H(0, current_player);
    if (now >= first_board && now <= last_board) {
        port = turn >= 0 && turn < 4 && human(turn) ? port_of(turn) : 0;
    }
    else {
        std::vector<int> ports;
        std::vector<Glyphs> seen;
        for (int player = 0; player < 4; player++) {
            // Before the players are chosen all four look like people on ports of their own: only what is plugged in counts.
            int candidate = port_of(player);
            if (!human(player) || (candidate > 0 && recompinput::get_port_device(candidate).keyboard)) {
                continue;
            }
            Glyphs glyphs = glyphs_of_port(candidate);
            if (std::find(seen.begin(), seen.end(), glyphs) == seen.end()) {
                seen.push_back(glyphs);
                ports.push_back(candidate);
            }
        }
        port = ports.empty() ? 0 : ports[frame / frames_each % ports.size()];
    }

    static Glyphs shown{};
    static bool first = true;
    Glyphs glyphs = glyphs_of_port(port);
    if (!first && glyphs == shown) {
        return;
    }
    first = false;
    shown = glyphs;
    std::unordered_map<uint64_t, uint64_t> variants;
    for (const Icon& icon : icons()) {
        if (glyphs[icon.button] != 0) {
            variants[icon.hash] = variant_of(icon.hash, glyphs[icon.button]);
        }
    }
    recompui::renderer::set_texture_variants(std::move(variants));
}
