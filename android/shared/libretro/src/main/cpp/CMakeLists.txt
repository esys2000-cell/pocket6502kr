cmake_minimum_required(VERSION 3.22)
project(pocket-libretro C)

# The libretro host, run in the engine process (SHARED_MODULES_DESIGN.md
# 9.10). The cores are separate libraries it opens at run time, packed by
# each family's app. Its PC tests are src/test/native/run-tests.sh (the C)
# and src/test/pc (these libraries in the JVM, for the pcTest task).

# The engine process's library: the host, its emulator thread and sound.
add_library(pocketlibretro SHARED
    host/lr_host.c
    host/screen_settle.c
    frames/frame_buffer.c
    typing/typing.c
    strokes/strokes.c
    runner/runner.c
    jni/engine_jni.c)
target_include_directories(pocketlibretro PRIVATE include extensions host frames typing strokes runner sound platform)
target_compile_options(pocketlibretro PRIVATE -std=c11 -Wall -Wextra -Werror)

# The app process's library: it only reads the frames the engine process writes.
add_library(pocketframes SHARED
    frames/frame_buffer.c
    jni/frames_jni.c)
target_include_directories(pocketframes PRIVATE frames)
target_compile_options(pocketframes PRIVATE -std=c11 -Wall -Wextra -Werror)

if(ANDROID)
    # The phone's sound stream, from :shared:sound (prefab).
    find_package(sound REQUIRED CONFIG)
    target_sources(pocketlibretro PRIVATE platform/platform_android.c sound/sound_ring.c sound/sound_out.c)
    target_link_libraries(pocketlibretro PRIVATE dl android sound::pocketsound log)
    target_sources(pocketframes PRIVATE jni/frames_bitmap_jni.c)
    target_link_libraries(pocketframes PRIVATE jnigraphics)
else()
    # The PC tests' build (src/test/pc): the same libraries, for the JVM
    # that runs the tests. POCKET_JDK is that JVM's JDK, for its JNI headers.
    if(NOT POCKET_JDK)
        message(FATAL_ERROR "the PC build needs -DPOCKET_JDK=<the tests' JDK>")
    endif()
    set(jni_headers ${POCKET_JDK}/include ${POCKET_JDK}/include/linux)
    target_sources(pocketlibretro PRIVATE platform/platform_linux.c sound/sound_out_silent.c)
    target_include_directories(pocketlibretro PRIVATE ${jni_headers})
    target_link_libraries(pocketlibretro PRIVATE dl pthread)
    target_include_directories(pocketframes PRIVATE ${jni_headers})
endif()
