#ifndef __MP_ANDROID_GLUE_H__
#define __MP_ANDROID_GLUE_H__

#include <string>

// The Android app's native half (android_glue.cpp), as main.cpp calls it.
namespace mp_android {
    // Once SDL is up.
    void init();
    // Each time events are polled, before they are: what the touch pad did since, and what the overlay shows.
    void update();
    // What the start menu asked for since the last call, or nothing: "start"; "rom", to pick one; "hd on" or "hd off",
    // the texture pack in the app; or the ID of a tab of the settings, to open them on.
    std::string take_command();
    // Whether there is a ROM to start with, and how a pick ended.
    void set_has_rom(bool rom);
    void answer_rom(bool taken);
}

#endif
