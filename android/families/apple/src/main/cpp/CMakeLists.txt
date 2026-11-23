cmake_minimum_required(VERSION 3.22)
project(pocket6502-android C CXX)

# Two emulation engines, each its own shared library:
#   applewin/  libpocket6502.so  Apple II, II Plus, IIe (AppleWin-audetto)
#   kegs/      libkegs.so        Apple IIgs (KEGS)
# Only one runs at a time (see IIGS_DESIGN.md).
#
# This file must stay the top-level CMakeLists: AppleWin's own CMake copies
# its debugger symbol files from ${CMAKE_SOURCE_DIR}/bin (bin/ here).
#
# 16 KB page alignment (required on Android 15+) is the NDK's default from
# r28; Gradle's convention plugins pin the NDK for every module.

# Both play through the phone's sound stream, from :shared:sound (prefab).
find_package(sound REQUIRED CONFIG)

add_subdirectory(applewin)
add_subdirectory(kegs)
