# Spike: build KEGS 1.38 without its desktop drivers.
#
#   Host:    cmake -G Ninja -B build-host -S tools/kegs-spike
#   Android: cmake -G Ninja -B build-arm64 -S tools/kegs-spike \
#              -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake \
#              -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26
cmake_minimum_required(VERSION 3.22)
project(kegs_spike C)

set(KEGS_SRC "${CMAKE_CURRENT_LIST_DIR}/../../KEGS/src" CACHE PATH "KEGS 1.38 src directory")
get_filename_component(KEGS_SRC "${KEGS_SRC}" ABSOLUTE)

# ON for Android; can be turned on for a host build to test the same files.
option(KEGS_ANDROID_DRIVERS "Use our Android sound/serial/joystick files" ${ANDROID})

# The KEGS core and our glue (kegs_core, kegs_machine), shared with the app.
include("${CMAKE_CURRENT_LIST_DIR}/../../android/families/apple/src/main/cpp/kegs/kegs_core.cmake")

option(KEGS_SPIKE_TOOLS "Build kegs_headless and the bare libkegs.so" ON)
if(KEGS_SPIKE_TOOLS)
  add_executable(kegs_headless kegs_headless.c)
  target_link_libraries(kegs_headless kegs_core)

  # The PC tests moved to the Apple family (android/families/apple/src/test/cpp/kegs, run by
  # ctest there); built here too for the spike's experiments.
  set(APP_KEGS_TESTS "${CMAKE_CURRENT_LIST_DIR}/../../android/families/apple/src/test/cpp/kegs")
  add_executable(kegs_relaunch "${APP_KEGS_TESTS}/kegs_relaunch.c" "${APP_KEGS_TESTS}/kegs_dump.c")
  target_link_libraries(kegs_relaunch kegs_machine)

  add_executable(kegs_input_test "${APP_KEGS_TESTS}/kegs_input_test.c")
  target_link_libraries(kegs_input_test kegs_machine)

  add_executable(kegs_script kegs_script.c)
  target_link_libraries(kegs_script kegs_machine)
  target_link_options(kegs_script PRIVATE
    "-Wl,--wrap=mockingboard_read,--wrap=mockingboard_write")
  # Check the key table against the real NDK header when there is one.
  file(GLOB NDK_KEYCODES_H
    "$ENV{HOME}/android-sdk/ndk/*/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/include/android/keycodes.h")
  if(NDK_KEYCODES_H)
    list(GET NDK_KEYCODES_H -1 NDK_KEYCODES_H)
    target_compile_definitions(kegs_input_test PRIVATE "NDK_KEYCODES_H=\"${NDK_KEYCODES_H}\"")
  endif()

  # The shape the app would load: one shared library, nothing exported yet.
  add_library(kegs SHARED kegs_headless.c)
  target_compile_definitions(kegs PRIVATE main=kegs_headless_main)
  target_compile_options(kegs PRIVATE -fvisibility=hidden)
  target_link_libraries(kegs kegs_core)
endif()
