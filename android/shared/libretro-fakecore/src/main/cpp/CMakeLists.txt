cmake_minimum_required(VERSION 3.22)
project(pocket-libretro-fakecore C)

# The same source the PC tests build (run-tests.sh).
set(LIBRETRO ${CMAKE_CURRENT_SOURCE_DIR}/../../../../libretro/src)

add_library(fake_libretro SHARED ${LIBRETRO}/test/native/fake_core.c)
target_include_directories(fake_libretro PRIVATE ${LIBRETRO}/main/cpp/include ${LIBRETRO}/main/cpp/extensions)
target_compile_options(fake_libretro PRIVATE -std=c11 -Wall -Wextra -Werror)
