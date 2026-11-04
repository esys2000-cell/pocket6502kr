cmake_minimum_required(VERSION 3.22)
project(pocket6502-android C CXX)

# Two emulation engines, each its own shared library:
#   applewin/  libpocket6502.so  Apple II, II Plus, IIe (AppleWin-audetto)
#   kegs/      libkegs.so        Apple IIgs (KEGS)   [added with the IIgs]
# Only one runs at a time (see IIGS_DESIGN.md).
#
# This file must stay the top-level CMakeLists: AppleWin's own CMake copies
# its debugger symbol files from ${CMAKE_SOURCE_DIR}/bin (bin/ here).

# 16KB page alignment (required on Android 15+), for every library.
add_link_options("-Wl,-z,max-page-size=16384")

add_subdirectory(applewin)
