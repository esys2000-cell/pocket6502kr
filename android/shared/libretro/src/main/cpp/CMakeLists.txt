cmake_minimum_required(VERSION 3.22)
project(pocket-libretro C)

# The libretro host, run in the engine process (SHARED_MODULES_DESIGN.md
# 9.10). The cores are separate libraries it opens at run time, packed by
# each family's app. Its PC tests are src/test/native/run-tests.sh.

# The engine process's library: the host, its emulator thread and sound.
add_library(pocketlibretro SHARED
    host/lr_host.c
    frames/frame_buffer.c
    typing/typing.c
    runner/runner.c
    sound/sound_ring.c
    sound/sound_out.c
    jni/engine_jni.c)
target_include_directories(pocketlibretro PRIVATE include host frames typing runner sound)
target_compile_options(pocketlibretro PRIVATE -std=c11 -Wall -Wextra -Werror)
target_link_libraries(pocketlibretro PRIVATE dl android aaudio log)

# The app process's library: it only reads the frames the engine process writes.
add_library(pocketframes SHARED
    frames/frame_buffer.c
    jni/frames_jni.c)
target_include_directories(pocketframes PRIVATE frames)
target_compile_options(pocketframes PRIVATE -std=c11 -Wall -Wextra -Werror)
target_link_libraries(pocketframes PRIVATE jnigraphics)
