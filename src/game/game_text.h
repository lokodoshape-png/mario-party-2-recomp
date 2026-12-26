#pragma once

#include "recomp.h"

namespace mp_game_text {
    // The game's on_init_callback: puts the translation beside the program, if there is one, where the hooks find it.
    void init(uint8_t* rdram, recomp_context* ctx);
    void set_enabled(bool enabled);
}
