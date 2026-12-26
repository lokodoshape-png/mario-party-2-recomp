// The Android app's native half: SDL's entry point, the pad drawn over the game (TouchOverlay.java) as an SDL virtual
// controller, a finger on the menus as RmlUi's mouse and wheel, the document picker behind Load ROM and Install Mods,
// what the start menu (menu/StartupManager.java) asks of the launcher under it,
// and the app going to the background and back. main.cpp calls the mp_android functions, from the thread that polls
// SDL's events; the Java side calls the JNI ones, from Android's UI thread, which only queue.

#include <array>
#include <atomic>
#include <condition_variable>
#include <cstdlib>
#include <filesystem>
#include <list>
#include <mutex>
#include <string>
#include <thread>
#include <utility>
#include <vector>

#include <unistd.h>
#include <android/log.h>
#include <jni.h>

#include "SDL.h"

#include "android_glue.h"

#include "recompui/recompui.h"
#include "recompui/renderer.h"
#include "ultramodern/ultramodern.hpp"

extern SDL_Window* window;
int mp_android_main(int argc, char** argv);

namespace {

// The pad.

struct PadEvent {
    int control; // an SDL_GameControllerButton, or AXIS_BASE + an SDL_GameControllerAxis
    Sint16 value;
};
constexpr int AXIS_BASE = 100;
constexpr int BUTTON_COUNT = SDL_CONTROLLER_BUTTON_DPAD_RIGHT + 1;
constexpr int AXIS_COUNT = SDL_CONTROLLER_AXIS_MAX;

std::mutex pad_mutex;
std::vector<PadEvent> pad_events;
std::atomic_bool pad_wanted = true;

int pad_index = -1;
SDL_Joystick* pad = nullptr;

void attach_pad() {
    SDL_VirtualJoystickDesc desc{};
    desc.version = SDL_VIRTUAL_JOYSTICK_DESC_VERSION;
    desc.type = SDL_JOYSTICK_TYPE_GAMECONTROLLER;
    desc.naxes = AXIS_COUNT;
    desc.nbuttons = BUTTON_COUNT;
    desc.button_mask = (1u << BUTTON_COUNT) - 1;
    desc.axis_mask = (1u << AXIS_COUNT) - 1;
    desc.name = "Touch";
    pad_index = SDL_JoystickAttachVirtualEx(&desc);
    if (pad_index < 0) {
        fprintf(stderr, "No touch pad: %s\n", SDL_GetError());
        return;
    }
    pad = SDL_JoystickOpen(pad_index);
    // A virtual axis starts at 0, which on a trigger (-32768 to 32767) is half pressed.
    SDL_JoystickSetVirtualAxis(pad, SDL_CONTROLLER_AXIS_TRIGGERLEFT, SDL_JOYSTICK_AXIS_MIN);
    SDL_JoystickSetVirtualAxis(pad, SDL_CONTROLLER_AXIS_TRIGGERRIGHT, SDL_JOYSTICK_AXIS_MIN);
}

// The device index moves as others come and go, so it is looked up by the pad's instance.
void detach_pad() {
    SDL_JoystickID id = SDL_JoystickInstanceID(pad);
    SDL_JoystickClose(pad);
    pad = nullptr;
    for (int i = 0; i < SDL_NumJoysticks(); i++) {
        if (SDL_JoystickGetDeviceInstanceID(i) == id) {
            SDL_JoystickDetachVirtual(i);
            break;
        }
    }
}

// The menus.

void push_mouse(Uint32 type, int x, int y) {
    SDL_Event event{};
    event.type = type;
    if (type == SDL_MOUSEMOTION) {
        event.motion.x = x;
        event.motion.y = y;
    }
    else {
        event.button.button = SDL_BUTTON_LEFT;
        event.button.state = type == SDL_MOUSEBUTTONDOWN ? SDL_PRESSED : SDL_RELEASED;
        event.button.clicks = 1;
        event.button.x = x;
        event.button.y = y;
    }
    SDL_PushEvent(&event);
}

void push_escape() {
    SDL_Event event{};
    event.type = SDL_KEYDOWN;
    event.key.state = SDL_PRESSED;
    event.key.keysym.scancode = SDL_SCANCODE_ESCAPE;
    event.key.keysym.sym = SDLK_ESCAPE;
    SDL_PushEvent(&event);
    event.type = SDL_KEYUP;
    event.key.state = SDL_RELEASED;
    SDL_PushEvent(&event);
}

// What the overlay shows, read by it a few times a second. Written on the thread that polls events.
constexpr jint STATE_MENU = 1;
constexpr jint STATE_GAME = 2;
constexpr jint STATE_LAUNCHER = 4;
constexpr jint STATE_ROM = 8;
constexpr jint STATE_ROM_REFUSED = 16;
constexpr jint STATE_ROM_TAKEN = 32;
std::atomic<jint> shown_state = 0;
std::atomic_bool has_rom = false;
std::atomic<jint> rom_answer = 0; // read once

// What the start menu asked for, for the launcher's thread.
std::mutex command_mutex;
std::string command;

// The document picker. One is open at a time (RecompFrontend's file.cpp).
std::mutex pick_mutex;
std::condition_variable pick_done;
bool pick_answered = false;
std::list<std::filesystem::path> picked;

// stdout and stderr go nowhere in an app: to Android's log, a line at a time, and to a file.
void log_output() {
    static int fds[2];
    if (pipe(fds) != 0) {
        return;
    }
    setvbuf(stdout, nullptr, _IOLBF, 0);
    setvbuf(stderr, nullptr, _IONBF, 0);
    dup2(fds[1], STDOUT_FILENO);
    dup2(fds[1], STDERR_FILENO);
    std::thread([]() {
        std::string line;
        FILE* file = getenv("MP_LOG") != nullptr ? fopen(getenv("MP_LOG"), "w") : nullptr; // GameActivity's shareLog()
        char buf[512];
        ssize_t n;
        while ((n = read(fds[0], buf, sizeof(buf))) > 0) {
            if (file != nullptr) {
                fwrite(buf, 1, n, file);
                fflush(file);
            }
            for (ssize_t i = 0; i < n; i++) {
                if (buf[i] == '\n' || line.size() > 900) {
                    __android_log_write(ANDROID_LOG_INFO, "MarioParty2", line.c_str());
                    line.clear();
                }
                if (buf[i] != '\n') {
                    line += buf[i];
                }
            }
        }
    }).detach();
}

// On the thread that polls events, as SDL tells it that Android moved the app: before SDL holds that thread for as long as
// the app is away, and once the new window is there.
int SDLCALL lifecycle(void*, SDL_Event* event) {
    switch (event->type) {
        case SDL_APP_WILLENTERBACKGROUND:
            ultramodern::set_vis_paused(true);
            break;
        case SDL_APP_DIDENTERFOREGROUND:
            if (window != nullptr) {
                recompui::renderer::android_window_resumed(window);
            }
            ultramodern::set_vis_paused(false);
            break;
    }
    return 0;
}

} // namespace

void mp_android::init() {
    SDL_AddEventWatch(lifecycle, nullptr);
}

void mp_android::update() {
    if (pad_wanted != (pad != nullptr)) {
        if (pad != nullptr) {
            detach_pad();
        }
        else {
            static bool failed = false;
            if (!failed) {
                attach_pad();
                failed = pad == nullptr;
            }
        }
    }

    std::vector<PadEvent> events;
    {
        std::lock_guard lock{ pad_mutex };
        // Up to the first control that changes twice, whose second change waits for the next update: a tap that starts
        // and ends between two updates is still seen pressed.
        std::array<bool, AXIS_BASE + AXIS_COUNT> changed{};
        size_t taken = 0;
        while (taken < pad_events.size()) {
            int control = pad_events[taken].control;
            if (control < AXIS_BASE || control > AXIS_BASE + SDL_CONTROLLER_AXIS_LEFTY) {
                if (changed[control]) {
                    break;
                }
                changed[control] = true;
            }
            taken++;
        }
        events.assign(pad_events.begin(), pad_events.begin() + taken);
        pad_events.erase(pad_events.begin(), pad_events.begin() + taken);
    }
    if (pad != nullptr) {
        for (const PadEvent& event : events) {
            if (event.control >= AXIS_BASE) {
                SDL_JoystickSetVirtualAxis(pad, event.control - AXIS_BASE, event.value);
            }
            else {
                SDL_JoystickSetVirtualButton(pad, event.control, event.value != 0);
            }
        }
    }

    bool launcher = recompui::get_launcher_context_id() != recompui::ContextId::null() &&
        recompui::is_context_shown(recompui::get_launcher_context_id());
    shown_state = (launcher ? STATE_LAUNCHER : 0) | (recompui::is_any_context_shown() && recompui::is_context_capturing_input() ? STATE_MENU : 0) |
        (ultramodern::is_game_started() ? STATE_GAME : 0);
}

std::string mp_android::take_command() {
    std::lock_guard lock{ command_mutex };
    return std::exchange(command, {});
}

void mp_android::set_has_rom(bool rom) {
    has_rom = rom;
}

void mp_android::answer_rom(bool taken) {
    has_rom = has_rom || taken;
    rom_answer = taken ? STATE_ROM_TAKEN : STATE_ROM_REFUSED;
}

std::list<std::filesystem::path> recomp_android_pick_files(bool multiple) {
    auto* env = static_cast<JNIEnv*>(SDL_AndroidGetJNIEnv());
    auto activity = static_cast<jobject>(SDL_AndroidGetActivity());
    if (env == nullptr || activity == nullptr) {
        return {};
    }
    {
        std::lock_guard lock{ pick_mutex };
        pick_answered = false;
        picked.clear();
    }
    jclass cls = env->GetObjectClass(activity);
    jmethodID pick = env->GetMethodID(cls, "pickFiles", "(Z)V");
    env->CallVoidMethod(activity, pick, static_cast<jboolean>(multiple));
    bool failed = env->ExceptionCheck();
    if (failed) {
        env->ExceptionDescribe();
        env->ExceptionClear();
    }
    env->DeleteLocalRef(cls);
    env->DeleteLocalRef(activity);
    if (failed) {
        return {};
    }
    std::unique_lock lock{ pick_mutex };
    pick_done.wait(lock, []() { return pick_answered; });
    return std::move(picked);
}

extern "C" {

// SDLActivity calls this on SDL's thread. The assets are beside the working directory, where RecompFrontend looks.
JNIEXPORT int SDL_main(int argc, char** argv) {
    log_output();
    if (const char* dir = getenv("MP_PROGRAM_DIR"); dir == nullptr || chdir(dir) != 0) {
        fprintf(stderr, "No program folder\n");
        return 1;
    }
    return mp_android_main(argc, argv);
}

#define JNI(ret, name) JNIEXPORT ret JNICALL Java_io_github_marioparty2recompiled_GameActivity_##name

JNI(void, nativePad)(JNIEnv*, jclass, jint control, jfloat value) {
    bool axis = control >= AXIS_BASE && control < AXIS_BASE + AXIS_COUNT;
    if (!axis && (control < 0 || control >= BUTTON_COUNT)) {
        return;
    }
    std::lock_guard lock{ pad_mutex };
    // Only the stick's last place counts, so its moves don't pile up.
    if (axis && !pad_events.empty() && pad_events.back().control == control && control <= AXIS_BASE + SDL_CONTROLLER_AXIS_LEFTY) {
        pad_events.pop_back();
    }
    pad_events.push_back({ control, static_cast<Sint16>(axis ? SDL_clamp(value, -1.0f, 1.0f) * 32767.0f : value) });
}

JNI(void, nativePadWanted)(JNIEnv*, jclass, jboolean wanted) {
    pad_wanted = wanted;
}

// 0 moved, 1 down, 2 up, in the window's pixels.
JNI(void, nativePointer)(JNIEnv*, jclass, jint action, jint x, jint y) {
    push_mouse(SDL_MOUSEMOTION, x, y);
    if (action != 0) {
        push_mouse(action == 1 ? SDL_MOUSEBUTTONDOWN : SDL_MOUSEBUTTONUP, x, y);
    }
}

// In wheel steps, up positive.
JNI(void, nativeScroll)(JNIEnv*, jclass, jfloat steps) {
    SDL_Event event{};
    event.type = SDL_MOUSEWHEEL;
    event.wheel.preciseY = steps;
    SDL_PushEvent(&event);
}

JNI(void, nativeBack)(JNIEnv*, jclass) {
    push_escape();
}

JNI(jint, nativeState)(JNIEnv*, jclass) {
    return shown_state | (has_rom ? STATE_ROM : 0) | rom_answer.exchange(0);
}

JNI(void, nativeCommand)(JNIEnv* env, jclass, jstring name) {
    const char* chars = env->GetStringUTFChars(name, nullptr);
    {
        std::lock_guard lock{ command_mutex };
        command = chars;
    }
    env->ReleaseStringUTFChars(name, chars);
}

JNI(void, nativePicked)(JNIEnv* env, jclass, jobjectArray paths) {
    std::list<std::filesystem::path> result;
    for (jsize i = 0; paths != nullptr && i < env->GetArrayLength(paths); i++) {
        auto path = static_cast<jstring>(env->GetObjectArrayElement(paths, i));
        const char* chars = env->GetStringUTFChars(path, nullptr);
        result.emplace_back(chars);
        env->ReleaseStringUTFChars(path, chars);
        env->DeleteLocalRef(path);
    }
    {
        std::lock_guard lock{ pick_mutex };
        picked = std::move(result);
        pick_answered = true;
    }
    pick_done.notify_all();
}

}
