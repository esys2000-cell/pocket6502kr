# libkegs.so: the Apple IIgs engine (KEGS 1.38, vendored in KEGS/), loaded
# by KegsBridge only when a IIgs is started. See IIGS_DESIGN.md section 3.

set(KEGS_SRC "${CMAKE_CURRENT_LIST_DIR}/../../../../../../KEGS/src")
get_filename_component(KEGS_SRC "${KEGS_SRC}" ABSOLUTE)
set(KEGS_ANDROID_DRIVERS ON)
include("${CMAKE_CURRENT_LIST_DIR}/kegs_core.cmake")

# KEGS keeps its state in C globals with plain names: hide everything but
# the JNI functions (JNIEXPORT), so nothing clashes or leaks.
target_compile_options(kegs_core PRIVATE -fvisibility=hidden)
target_compile_options(kegs_machine PRIVATE -fvisibility=hidden)

add_library(kegs SHARED jni_kegs.c)
target_compile_options(kegs PRIVATE -fvisibility=hidden -Wall)
target_link_libraries(kegs kegs_machine jnigraphics aaudio log)
