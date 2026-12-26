# The Android app

An arm64 app of the same program: SDL's activity, RT64 on Vulkan, RecompFrontend's launcher and menus, and a touch
overlay. **Status: it builds and links; it hasn't been run on a device yet.** Android 9 or later, with a Vulkan 1.1
driver.

## Building

On Linux, with the ROM at `roms/marioparty2.us.z64` (the game's code is made from it, so there is no app without it, and
none in CI):

```sh
git submodule update --init --recursive
ANDROID_HOME=<the Android SDK> bash tools/build_android.sh   # out/MarioParty2Recompiled.apk
```

The script's header lists what it needs. The APK holds no ROM: the player picks theirs with Load ROM.

## How it fits together

- `android/app`: `GameActivity.java` (the program's files out of the APK, Android's document picker, the back button,
  gamepads coming and going) and `TouchOverlay.java` (everything a finger does; its header says how).
- `android/native/android_glue.cpp`: SDL's entry point and the calls between the two sides. The touch pad is an SDL
  virtual controller, so the game and the Controls page see it as any other. It goes when a gamepad is connected, which
  is then player 1's.
- `android/patches`: the app's changes to `lib/`'s rt64, plume, N64ModernRuntime and RecompFrontend, which
  `CMakeLists.txt` applies over N64Recomp-browser's. After changing one of those checkouts, `android/patches/export.sh`
  writes them anew.
- The Android parts of RT64 and plume (the surface Android takes away and gives back, the inlined compute shaders and the
  texture set sizes Adreno's drivers need) are from [ogdanimal](https://github.com/ogdanimal)'s forks for
  [Goemon64Recomp-Android](https://github.com/ogdanimal/Goemon64Recomp-Android). GPUs without dual-source blending, which
  no Mali has, draw with one shader output, as the web build does.

## Touch

- In the menus: tap to click, drag up or down to scroll, sideways to move a slider. Android's back closes a menu.
- In the game: the stick starts wherever the left thumb lands, and a finger can slide from one button to the next. The
  button at the top opens the menu; holding it opens the editor, which moves and sizes each control.

## Texture packs

RT64 packs (`.rtz`) go in with Mods, Install Mods, as on the desktop (`lib/mario-party-engine/docs/mods.md`). A pack made
from the game's own pictures isn't published here: it is ROM-derived.

## Not done

- Trying it on devices.
- The launcher and settings in Portuguese (only the overlay's own text is), and the game's text.
- An HD texture pack.

## The start menu

Until the game starts, `menu/StartupManager.java` draws over the native launcher: the intro, the main menu and its screens.
What it does it asks of `GameActivity`, which passes a command to `run_menu_command` (`src/main/main.cpp`), as the
launcher's own options would. Settings opens RecompFrontend's tabs, where every option is the engine's. Its pictures
(`res/drawable-nodpi`) are rendered for the project from plain shapes, its sounds are made in `menu/AudioManager.java`, its
music by `tools/menu_music.py` (`res/raw/menu_music.ogg`), and its font is Lilita One, by Juan Montoreano, under the SIL Open Font License.

## Language

`MP_LANGUAGE=pt`, which the app sets from its own option or the phone's language, puts the menus in Brazilian Portuguese; a
desktop program with no `MP_LANGUAGE` goes by the system's language
(`src/game/menu_text.cpp`). The game's own text needs a file made from the ROM, `roms/game_text.bin`
(`src/game/game_text.cpp` says its format), and a texture pack for the whole app is
`roms/hd.rtz`, with the pictures of words in Portuguese in `roms/hd_pt.rtz` and those
of each kind of controller's buttons in `roms/hd_buttons.rtz` and `roms/button_icons.txt` (`src/game/button_icons.cpp`). They go in the APK when
they are there, and never in git: an APK built with them is for its builder's own use.
