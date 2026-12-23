# The Android app's changes to lib/rt64, plume, N64ModernRuntime and RecompFrontend, applied over N64Recomp-browser's
# patches (which the CMakeLists.txt that includes this has just applied). Each is applied once: one that reverses
# cleanly is in already.
#
# Made anew from a changed checkout by android/patches/export.sh.
foreach (row "rt64|rt64" "plume|rt64/src/contrib/plume" "N64ModernRuntime|N64ModernRuntime" "RecompFrontend|RecompFrontend")
    string(REPLACE "|" ";" row "${row}")
    list(GET row 0 name)
    list(GET row 1 path)
    set(dir ${CMAKE_SOURCE_DIR}/lib/${path})
    set(patch ${CMAKE_SOURCE_DIR}/android/patches/${name}.patch)
    execute_process(COMMAND git apply --whitespace=nowarn --reverse --check ${patch} WORKING_DIRECTORY ${dir}
        RESULT_VARIABLE missing OUTPUT_QUIET ERROR_QUIET)
    if (missing)
        execute_process(COMMAND git apply --whitespace=nowarn ${patch} WORKING_DIRECTORY ${dir} RESULT_VARIABLE failed)
        if (failed)
            message(FATAL_ERROR "android/patches/${name}.patch doesn't apply to lib/${path}")
        endif()
        message(STATUS "Android: patched lib/${path}")
    endif()
endforeach()
