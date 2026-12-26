# The Windows program built on Linux, with LLVM's MinGW (github.com/mstorsjo/llvm-mingw) and none of Microsoft's SDK:
#
#     cmake -S . -B build/win -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE=tools/mingw/toolchain.cmake \
#         -DLLVM_MINGW=<where it is unpacked> -DRT64_FILE_TO_C=<file_to_c> -DPATCHES_C_COMPILER=clang -DPATCHES_LD=ld.lld
#
# tools/build_windows.sh runs it and packs the program. include/ has the headers' names as Windows' SDK writes them (a
# Linux folder tells Windows.h from windows.h), and compat.h what the code takes for granted of Microsoft's library.
set(CMAKE_SYSTEM_NAME Windows)
set(CMAKE_SYSTEM_PROCESSOR AMD64)
set(LLVM_MINGW /opt/mingw CACHE PATH "LLVM's MinGW")
list(APPEND CMAKE_TRY_COMPILE_PLATFORM_VARIABLES LLVM_MINGW)
set(prefix ${LLVM_MINGW}/bin/x86_64-w64-mingw32-)
set(CMAKE_C_COMPILER ${prefix}clang)
set(CMAKE_CXX_COMPILER ${prefix}clang++)
set(CMAKE_RC_COMPILER ${prefix}windres)
set(CMAKE_FIND_ROOT_PATH ${LLVM_MINGW}/x86_64-w64-mingw32)
set(CMAKE_FIND_ROOT_PATH_MODE_PROGRAM NEVER)
set(CMAKE_FIND_ROOT_PATH_MODE_LIBRARY ONLY)
set(CMAKE_FIND_ROOT_PATH_MODE_INCLUDE ONLY)
set(CMAKE_C_FLAGS_INIT "-isystem ${CMAKE_CURRENT_LIST_DIR}/include")
set(CMAKE_CXX_FLAGS_INIT "-isystem ${CMAKE_CURRENT_LIST_DIR}/include -include ${CMAKE_CURRENT_LIST_DIR}/compat.h -Wno-everything")
