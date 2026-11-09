cmake_minimum_required(VERSION 3.16)
project(android-keyboard-state-tests LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

enable_testing()

add_executable(android_keyboard_state_test
    android_keyboard_state_test.cpp
    ../../main/cpp/applewin/android_keyboard_state.cpp
)
target_include_directories(android_keyboard_state_test PRIVATE
    ../../main/cpp/applewin
)

add_test(
    NAME android_keyboard_state
    COMMAND android_keyboard_state_test
)

# The IIgs engine's tests (KEGS); see kegs/CMakeLists.txt for the ROM paths.
add_subdirectory(kegs)

