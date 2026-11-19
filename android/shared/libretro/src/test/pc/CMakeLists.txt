cmake_minimum_required(VERSION 3.22)
project(pocket-libretro-pc-tests C)

# What the pcTest tasks load into their JVM (pocket.libretro.pc-tests): the
# engine's own libraries built for the PC, the pretend core, and the tests'
# own reach into the host (pc_host_jni.c). Built by buildPcHost
# (pocket.libretro.pc-host), which puts them all in one folder, the JVM's
# library path (CMAKE_LIBRARY_OUTPUT_DIRECTORY).
set(LIBRETRO ${CMAKE_CURRENT_SOURCE_DIR}/../..)

add_subdirectory(${LIBRETRO}/main/cpp libretro)

add_library(fake_libretro SHARED ${LIBRETRO}/test/native/fake_core.c)
target_include_directories(fake_libretro PRIVATE ${LIBRETRO}/main/cpp/include ${LIBRETRO}/main/cpp/extensions)
target_compile_options(fake_libretro PRIVATE -std=c11 -Wall -Wextra -Werror)

add_library(pocketpctest SHARED pc_host_jni.c)
target_include_directories(pocketpctest PRIVATE
    ${LIBRETRO}/main/cpp/include ${LIBRETRO}/main/cpp/extensions
    ${LIBRETRO}/main/cpp/host ${LIBRETRO}/main/cpp/frames ${LIBRETRO}/main/cpp/runner
    ${POCKET_JDK}/include ${POCKET_JDK}/include/linux)
target_compile_options(pocketpctest PRIVATE -std=c11 -Wall -Wextra -Werror)
target_link_libraries(pocketpctest PRIVATE pocketlibretro)
set_target_properties(pocketpctest PROPERTIES BUILD_RPATH "$ORIGIN")
