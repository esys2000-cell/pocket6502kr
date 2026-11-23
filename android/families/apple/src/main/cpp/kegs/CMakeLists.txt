# libkegs.so: the Apple IIgs engine (KEGS 1.38, unpacked in KEGS/), loaded
# by KegsBridge only when a IIgs is started. See IIGS_DESIGN.md section 3.

# KEGS's src/ folder, passed in by Gradle (families/apple/build.gradle.kts).
if(NOT EXISTS "${KEGS_SRC}/defc.h")
  message(FATAL_ERROR "KEGS source not found at '${KEGS_SRC}'. Run tools/fetch-engines.sh.")
endif()
set(KEGS_ANDROID_DRIVERS ON)
include("${CMAKE_CURRENT_LIST_DIR}/kegs_core.cmake")

# KEGS keeps its state in C globals with plain names: hide everything but
# the JNI functions (JNIEXPORT), so nothing clashes or leaks.
target_compile_options(kegs_core PRIVATE -fvisibility=hidden)
target_compile_options(kegs_machine PRIVATE -fvisibility=hidden)

add_library(kegs SHARED jni_kegs.c)
target_compile_options(kegs PRIVATE -fvisibility=hidden -Wall)
target_link_libraries(kegs kegs_machine sound::pocketsound jnigraphics log)
