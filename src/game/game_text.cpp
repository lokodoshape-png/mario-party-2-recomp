// The game's text in another language. Every message is in one table in the ROM (a count, an offset an entry, each a
// length and its bytes), which two functions load by its address: us.toml's hooks there give them another one's. The
// message font's hook, at each letter, writes the letters the font lacks into the font the game has loaded.
//
// The translation is a file beside the program, assets/game_text.bin, which no build of the repo has: it is made from
// the game's own text, so it never goes in git. "MPTX", then big-endian: how many letters, the table's size; a letter's
// code, its width and its picture (12 rows of 10 texels, 4 bits each) for each; and the table, as the ROM has it.

#include <atomic>
#include <cstdio>
#include <cstring>
#include <fstream>
#include <iterator>
#include <vector>

#include "librecomp/game.hpp"
#include "util/file.h"

#include "game_text.h"

static constexpr uint32_t original_table = 0x1142DD0;
static constexpr gpr widths = (gpr)(int32_t)0x800CD888;
static constexpr size_t letter_bytes = 60;
static constexpr size_t letter_record = 2 + letter_bytes;
static constexpr int first_letter = 0x30;

static std::atomic<bool> enabled = true;
static std::vector<uint8_t> letters;
static uint32_t table = original_table;

static uint32_t read_u32(const std::vector<uint8_t>& data, size_t at) {
    return (uint32_t)data[at] << 24 | data[at + 1] << 16 | data[at + 2] << 8 | data[at + 3];
}

// Puts the file's table after the ROM's end, once a run.
static void load() {
    static bool loaded = false;
    if (loaded) {
        return;
    }
    loaded = true;
    std::ifstream file(recompui::file::get_asset_path("game_text.bin"), std::ios::binary);
    std::vector<uint8_t> data{ std::istreambuf_iterator<char>(file), std::istreambuf_iterator<char>() };
    if (data.size() < 12 || memcmp(data.data(), "MPTX", 4) != 0) {
        return;
    }
    size_t count = read_u32(data, 4);
    size_t size = read_u32(data, 8);
    if (count > 256 || data.size() != 12 + count * letter_record + size) {
        fprintf(stderr, "game_text.bin is cut short\n");
        return;
    }
    auto text = data.begin() + 12 + count * letter_record;
    letters.assign(data.begin() + 12, text);
    std::span<const uint8_t> original = recomp::get_rom();
    std::vector<uint8_t> rom(original.begin(), original.end());
    rom.resize((rom.size() + 15) & ~(size_t)15);
    table = (uint32_t)rom.size();
    rom.insert(rom.end(), text, data.end());
    rom.resize(rom.size() + 64); // the game reads past an entry's end
    recomp::set_rom_contents(std::move(rom));
    printf("Game text: %zu letters, %zu bytes\n", count, size);
}

static bool shown = false;

void mp_game_text::set_enabled(bool value) {
    enabled = value;
}

void mp_game_text::init(uint8_t* rdram, recomp_context*) {
    load();
    shown = enabled && table != original_table;
    for (size_t i = 0; shown && i < letters.size(); i += letter_record) {
        MEM_B(letters[i], widths) = letters[i + 1];
    }
}

extern "C" gpr mp_game_text_table(gpr rom) {
    return shown && (uint32_t)rom == original_table ? (gpr)(int32_t)table : rom;
}

// font: the font's file in the game's memory, whose third word is where its pictures begin.
extern "C" void mp_game_text_font(uint8_t* rdram, gpr font, gpr code) {
    if (!shown) {
        return;
    }
    gpr pictures = font + MEM_W(8, font);
    for (size_t i = 0; i < letters.size(); i += letter_record) {
        if (letters[i] == (uint8_t)code) {
            gpr picture = pictures + (letters[i] - first_letter) * (int)letter_bytes;
            for (size_t j = 0; j < letter_bytes; j++) {
                MEM_B(j, picture) = letters[i + 2 + j];
            }
            return;
        }
    }
}
