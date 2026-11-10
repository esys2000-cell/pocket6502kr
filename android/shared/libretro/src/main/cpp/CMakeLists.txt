cmake_minimum_required(VERSION 3.22)
project(pocket-libretro C)

# The libretro host, run in the engine process (SHARED_MODULES_DESIGN.md
# 9.10). The cores are separate libraries it opens at run time, packed by
# each family's app. Its PC tests are src/test/native/run-tests.sh.

add_library(pocketlibretro SHARED
    host/lr_host.c
    frames/frame_buffer.c
    typing/typing.c
    runner/runner.c
    sound/sound_ring.c)
target_include_directories(pocketlibretro PRIVATE include host frames typing runner sound)
target_compile_options(pocketlibretro PRIVATE -std=c11 -Wall -Wextra -Werror)
target_link_libraries(pocketlibretro PRIVATE dl)
