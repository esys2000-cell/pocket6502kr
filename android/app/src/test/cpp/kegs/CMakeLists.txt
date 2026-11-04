# PC tests for the IIgs engine (libkegs.so's code, without JNI): the same
# KEGS core and kegs_machine.c the app builds, with our Android drivers.
#
# Apple's ROMs aren't in the repo. Give their paths (and a boot disk for
# kegs_relaunch, e.g. GS/OS System 6.0.1) when configuring; without them
# the tests show as skipped:
#
#   cmake -G Ninja -B build-tests -S android/app/src/test/cpp \
#     -DKEGS_TEST_ROM03=.../AppleIIgs_ROM03.rom \
#     -DKEGS_TEST_ROM01=.../AppleIIgs_ROM01.rom \
#     -DKEGS_TEST_DISK=.../GSOS-System601.po
#   cmake --build build-tests && ctest --test-dir build-tests --output-on-failure

enable_language(C)

set(KEGS_TEST_ROM03 "" CACHE FILEPATH "IIgs ROM 03 (256 KB) for the KEGS tests")
set(KEGS_TEST_ROM01 "" CACHE FILEPATH "IIgs ROM 01 (128 KB) for kegs_relaunch")
set(KEGS_TEST_DISK "-" CACHE FILEPATH "Boot disk for kegs_relaunch (- for none)")

set(APP_KEGS "${CMAKE_CURRENT_LIST_DIR}/../../../main/cpp/kegs")
set(KEGS_SRC "${CMAKE_CURRENT_LIST_DIR}/../../../../../../KEGS/src")
get_filename_component(KEGS_SRC "${KEGS_SRC}" ABSOLUTE)
set(KEGS_ANDROID_DRIVERS ON)
include("${APP_KEGS}/kegs_core.cmake")

add_executable(kegs_input_test kegs_input_test.c)
target_link_libraries(kegs_input_test kegs_machine)
# Check the key table against the real NDK header when there is one.
file(GLOB NDK_KEYCODES_H
  "$ENV{HOME}/android-sdk/ndk/*/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/include/android/keycodes.h")
if(NDK_KEYCODES_H)
  list(GET NDK_KEYCODES_H -1 NDK_KEYCODES_H)
  target_compile_definitions(kegs_input_test PRIVATE "NDK_KEYCODES_H=\"${NDK_KEYCODES_H}\"")
endif()

add_executable(kegs_relaunch kegs_relaunch.c)
target_link_libraries(kegs_relaunch kegs_machine)

# Each test gets its own scratch folder (config.kegs, kegs.log).
foreach(t kegs_input kegs_relaunch)
  file(MAKE_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}/${t}_run")
endforeach()

add_test(NAME kegs_input
  COMMAND kegs_input_test "${KEGS_TEST_ROM03}" "${CMAKE_CURRENT_BINARY_DIR}/kegs_input_run")
add_test(NAME kegs_relaunch
  COMMAND kegs_relaunch reset "${KEGS_TEST_ROM03}" "${KEGS_TEST_ROM01}" "${KEGS_TEST_DISK}" 8
  WORKING_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}/kegs_relaunch_run")
set_tests_properties(kegs_input kegs_relaunch PROPERTIES SKIP_RETURN_CODE 77)
