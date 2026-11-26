# KEGS 1.38 core + our glue, as static libraries. Included by the app
# (cpp/kegs/CMakeLists.txt) and by the PC tests,
# so both build the same files.
#
# In:  KEGS_SRC              KEGS/src directory
#      KEGS_ANDROID_DRIVERS  ON: our sound / serial / joystick files
# Out: kegs_core, kegs_machine (static, position-independent)

set(KEGS_GLUE "${CMAKE_CURRENT_LIST_DIR}")

# OBJECTS from KEGS/src/Makefile (ldvars), plus compile_time.c. Left out:
# xdriver, windriver, macsnd_driver, win32snd_driver, pulseaudio_driver.
set(KEGS_CORE
    adb engine_c clock config debugger scc scc_socket_driver scc_windriver
    scc_unixdriver iwm joystick_driver moremem paddles mockingboard sim65816
    smartport doc sound sound_driver woz unshk undeflate dynapro dyna_type
    dyna_filt dyna_validate applesingle video voc compile_time)

if(KEGS_ANDROID_DRIVERS)
  # sound_driver.c needs Linux OSS (<sys/soundcard.h>), scc_unixdriver.c
  # needs termios.c_ispeed (neither builds against Bionic), and the app owns
  # the joystick. KEGS stays untouched; our own versions replace them (the
  # same way the app swaps AppleWin's Keyboard.cpp).
  list(REMOVE_ITEM KEGS_CORE sound_driver scc_unixdriver joystick_driver)
endif()
list(TRANSFORM KEGS_CORE PREPEND "${KEGS_SRC}/")
list(TRANSFORM KEGS_CORE APPEND ".c")

add_library(kegs_core STATIC ${KEGS_CORE})
target_include_directories(kegs_core PUBLIC "${KEGS_SRC}")
target_compile_options(kegs_core PRIVATE -O2 -fomit-frame-pointer -w)
set_target_properties(kegs_core PROPERTIES POSITION_INDEPENDENT_CODE ON)
target_link_libraries(kegs_core PUBLIC m)

if(KEGS_ANDROID_DRIVERS)
  target_sources(kegs_core PRIVATE
    "${KEGS_GLUE}/android_sound_driver.c"
    "${KEGS_GLUE}/android_scc_stub.c"
    "${KEGS_GLUE}/android_joystick_driver.c")
  target_include_directories(kegs_core PRIVATE "${KEGS_GLUE}")
  # For code built against kegs_core (the PC tests): our drivers are in.
  target_compile_definitions(kegs_core INTERFACE KEGS_ANDROID_DRIVERS=1)
endif()

# What the app adds on top of KEGS: frame step, new machine, key input,
# joystick, battery RAM config (kegs_machine.h).
add_library(kegs_machine STATIC "${KEGS_GLUE}/kegs_machine.c" "${KEGS_GLUE}/kegs_state.c")
# common/: what both Apple engines share with the app (apple_text_screen.h).
target_include_directories(kegs_machine PUBLIC "${KEGS_GLUE}" "${KEGS_GLUE}/../common")
# zlib packs the save states: the NDK's (libz.so, part of Android) or the PC's.
target_link_libraries(kegs_machine PUBLIC kegs_core z)
set_target_properties(kegs_machine PROPERTIES POSITION_INDEPENDENT_CODE ON)

if(KEGS_ANDROID_DRIVERS)
  # android_joystick_driver.c (in kegs_core) calls back into kegs_machine.
  target_link_libraries(kegs_core PUBLIC kegs_machine)
endif()
