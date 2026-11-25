cmake_minimum_required(VERSION 3.22)
project(pocket-sound C)

# The phone's sound output, for every machine (sound_stream.h), published to
# the modules that play sound through prefab. Its PC tests are
# src/test/native/run-tests.sh, against a fake AAudio.
add_library(pocketsound SHARED sound_stream.c)
target_include_directories(pocketsound PUBLIC include)
target_compile_options(pocketsound PRIVATE -std=c11 -Wall -Wextra -Werror)
target_link_libraries(pocketsound PRIVATE aaudio log)
