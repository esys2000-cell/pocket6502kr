# Spike: build KEGS 1.38 without its desktop drivers.
#
#   Host:    cmake -G Ninja -B build-host -S tools/kegs-spike
#   Android: cmake -G Ninja -B build-arm64 -S tools/kegs-spike \
#              -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake \
#              -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26
cmake_minimum_required(VERSION 3.22)
project(kegs_spike C)

set(KEGS_SRC "${CMAKE_CURRENT_LIST_DIR}/../../KEGS/src" CACHE PATH "KEGS 1.38 src directory")
# Our Android glue for KEGS (shared with the app): kegs_machine, drivers.
set(KEGS_GLUE "${CMAKE_CURRENT_LIST_DIR}/../../android/app/src/main/cpp/kegs")

# OBJECTS from KEGS/src/Makefile (ldvars), plus compile_time.c. Left out:
# xdriver, windriver, macsnd_driver, win32snd_driver, pulseaudio_driver.
set(KEGS_CORE
    adb engine_c clock config debugger scc scc_socket_driver scc_windriver
    scc_unixdriver iwm joystick_driver moremem paddles mockingboard sim65816
    smartport doc sound sound_driver woz unshk undeflate dynapro dyna_type
    dyna_filt dyna_validate applesingle video voc compile_time)
list(TRANSFORM KEGS_CORE PREPEND "${KEGS_SRC}/")
list(TRANSFORM KEGS_CORE APPEND ".c")

add_library(kegs_core STATIC ${KEGS_CORE})
target_include_directories(kegs_core PUBLIC "${KEGS_SRC}")
target_compile_options(kegs_core PRIVATE -O2 -fomit-frame-pointer -w)
set_target_properties(kegs_core PROPERTIES POSITION_INDEPENDENT_CODE ON)
target_link_libraries(kegs_core PUBLIC m)

# ON for Android; can be turned on for a host build to test the same files.
option(KEGS_ANDROID_DRIVERS "Use our Android sound/serial files" ${ANDROID})

if(KEGS_ANDROID_DRIVERS)
  # Two KEGS files don't build against Bionic: sound_driver.c needs Linux
  # OSS (<sys/soundcard.h>) and scc_unixdriver.c needs termios.c_ispeed.
  # KEGS stays untouched; our own versions replace them (the same way the
  # app swaps AppleWin's Keyboard.cpp).
  get_target_property(KEGS_CORE_SOURCES kegs_core SOURCES)
  list(FILTER KEGS_CORE_SOURCES EXCLUDE REGEX "/(sound_driver|scc_unixdriver)\\.c$")
  set_property(TARGET kegs_core PROPERTY SOURCES "${KEGS_CORE_SOURCES}")
  target_sources(kegs_core PRIVATE
    "${KEGS_GLUE}/android_sound_driver.c"
    "${KEGS_GLUE}/android_scc_stub.c")
  target_compile_definitions(kegs_core INTERFACE KEGS_SPIKE_AUDIO_RING=1)
endif()

# What the app adds on top of KEGS: frame step, new machine, key input,
# battery RAM config (kegs_machine.h). Shared by the app and the PC tests.
add_library(kegs_machine STATIC "${KEGS_GLUE}/kegs_machine.c")
target_include_directories(kegs_machine PUBLIC "${KEGS_GLUE}")
target_link_libraries(kegs_machine PUBLIC kegs_core)
set_target_properties(kegs_machine PROPERTIES POSITION_INDEPENDENT_CODE ON)

option(KEGS_SPIKE_TOOLS "Build kegs_headless and the bare libkegs.so" ON)
if(KEGS_SPIKE_TOOLS)
  add_executable(kegs_headless kegs_headless.c)
  target_link_libraries(kegs_headless kegs_core)

  add_executable(kegs_relaunch kegs_relaunch.c)
  target_link_libraries(kegs_relaunch kegs_machine)

  add_executable(kegs_input_test kegs_input_test.c)
  target_link_libraries(kegs_input_test kegs_machine)

  add_executable(kegs_script kegs_script.c)
  target_link_libraries(kegs_script kegs_machine)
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
