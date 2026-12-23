#ifndef __MP_ANDROID_GLUE_H__
#define __MP_ANDROID_GLUE_H__

// The Android app's native half (android_glue.cpp), as main.cpp calls it.
namespace mp_android {
    // Once SDL is up.
    void init();
    // Each time events are polled, before they are: what the touch pad did since, and what the overlay shows.
    void update();
}

#endif
