# PC tests for the IIgs engine (libkegs.so's code, without JNI): the same
# KEGS core and kegs_machine.c the app builds, with our Android drivers.
#
# Apple's ROMs aren't committed. Put them (and a boot disk for
# kegs_relaunch, e.g. GS/OS System 6.0.1) in the repo's gitignored folders,
# named as the app names them:
#
#   roms/AppleIIgs_ROM03.rom   roms/AppleIIgs_ROM01.rom
#   disks/GSOS-System601.po   disks/1942.2mg (a IIgs game, for kegs_state_test)
#
# or give other paths with -DKEGS_TEST_ROM03= / -DKEGS_TEST_ROM01= /
# -DKEGS_TEST_DISK=. A test whose files aren't there shows as skipped.
#
#   cmake -G Ninja -B build-tests -S android/families/apple/src/test/cpp
#   cmake --build build-tests && ctest --test-dir build-tests --output-on-failure

enable_language(C)

get_filename_component(REPO_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../../../../../.." ABSOLUTE)
set(KEGS_TEST_ROM03 "${REPO_ROOT}/roms/AppleIIgs_ROM03.rom" CACHE FILEPATH "IIgs ROM 03 (256 KB) for the KEGS tests")
set(KEGS_TEST_ROM01 "${REPO_ROOT}/roms/AppleIIgs_ROM01.rom" CACHE FILEPATH "IIgs ROM 01 (128 KB) for kegs_relaunch")
set(KEGS_TEST_DISK "${REPO_ROOT}/disks/GSOS-System601.po" CACHE FILEPATH "Boot disk for kegs_relaunch (- for none)")
set(KEGS_TEST_GAME "${REPO_ROOT}/disks/1942.2mg" CACHE FILEPATH "A IIgs game with Ensoniq music (3.5\") for kegs_state_test")

set(APP_KEGS "${CMAKE_CURRENT_LIST_DIR}/../../../main/cpp/kegs")
set(KEGS_SRC "${REPO_ROOT}/KEGS/src")
set(KEGS_ANDROID_DRIVERS ON)
include("${APP_KEGS}/kegs_core.cmake")

add_executable(kegs_input_test kegs_input_test.c kegs_test_util.c)
target_link_libraries(kegs_input_test kegs_machine)
# Check the key table against the real NDK header when there is one.
file(GLOB NDK_KEYCODES_H
  "$ENV{HOME}/android-sdk/ndk/*/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/include/android/keycodes.h")
if(NDK_KEYCODES_H)
  list(GET NDK_KEYCODES_H -1 NDK_KEYCODES_H)
  target_compile_definitions(kegs_input_test PRIVATE "NDK_KEYCODES_H=\"${NDK_KEYCODES_H}\"")
endif()

# kegs_globals.h's declarations against KEGS's definitions, by symbol size.
add_executable(kegs_globals_test kegs_globals_test.c)
target_link_libraries(kegs_globals_test kegs_machine)
find_program(KEGS_NM NAMES nm llvm-nm REQUIRED)
add_custom_command(TARGET kegs_globals_test POST_BUILD
  COMMAND "${KEGS_NM}" -S --defined-only "$<TARGET_FILE:kegs_globals_test>"
    > "${CMAKE_CURRENT_BINARY_DIR}/kegs_globals_test.nm")
add_test(NAME kegs_globals
  COMMAND kegs_globals_test "${CMAKE_CURRENT_BINARY_DIR}/kegs_globals_test.nm")

add_executable(kegs_relaunch kegs_relaunch.c kegs_dump.c)
target_link_libraries(kegs_relaunch kegs_machine)

# Save states: save, then load in a new process and compare frame by frame.
add_executable(kegs_state_test kegs_state_test.c kegs_dump.c kegs_test_util.c)
target_link_libraries(kegs_state_test kegs_machine)

# 5.25" disks for kegs_disk_test: the ones that come with AppleWin (the
# app builds from AppleWin-audetto/, so they're there).
set(KEGS_TEST_DOS33 "${REPO_ROOT}/AppleWin-audetto/bin/DOS 3.3 System Master - 680-0210-A.dsk"
  CACHE FILEPATH "DOS 3.3 140 KB disk for kegs_disk_test")
set(KEGS_TEST_PRODOS "${REPO_ROOT}/AppleWin-audetto/bin/ProDOS_2_4_3.po"
  CACHE FILEPATH "ProDOS 140 KB disk for kegs_disk_test")
add_executable(kegs_disk_test kegs_disk_test.c kegs_test_util.c)
target_link_libraries(kegs_disk_test kegs_machine)

# Not a test: records a IIgs game's sound to a WAV (kegs_sound_record.c).
add_executable(kegs_sound_record kegs_sound_record.c kegs_test_util.c)
target_link_libraries(kegs_sound_record kegs_machine)

# Not a test: boots a disk and reports what it reached (kegs_boot_probe.c),
# for tools/asimov/appleiigs/rom_test.py.
add_executable(kegs_boot_probe kegs_boot_probe.c kegs_test_util.c)
target_link_libraries(kegs_boot_probe kegs_machine)

# Each test gets its own scratch folder (config.kegs, kegs.log).
foreach(t kegs_input kegs_relaunch kegs_disk kegs_state)
  file(MAKE_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}/${t}_run")
endforeach()

add_test(NAME kegs_input
  COMMAND kegs_input_test "${KEGS_TEST_ROM03}" "${CMAKE_CURRENT_BINARY_DIR}/kegs_input_run")
add_test(NAME kegs_relaunch
  COMMAND kegs_relaunch reset "${KEGS_TEST_ROM03}" "${KEGS_TEST_ROM01}" "${KEGS_TEST_DISK}" 8
  WORKING_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}/kegs_relaunch_run")
add_test(NAME kegs_disk
  COMMAND kegs_disk_test "${KEGS_TEST_ROM03}" "${KEGS_TEST_ROM01}" "${KEGS_TEST_DOS33}"
    "${KEGS_TEST_PRODOS}" "${CMAKE_CURRENT_BINARY_DIR}/kegs_disk_run" "${KEGS_TEST_DISK}")
add_test(NAME kegs_state
  COMMAND kegs_state_test "${KEGS_TEST_ROM03}" "${CMAKE_CURRENT_BINARY_DIR}/kegs_state_run"
    "${KEGS_TEST_DISK}" "${KEGS_TEST_DOS33}" "${KEGS_TEST_GAME}")
set_tests_properties(kegs_input kegs_relaunch kegs_disk kegs_state PROPERTIES SKIP_RETURN_CODE 77)
