cmake_minimum_required(VERSION 3.22)
project(kegs_spike_app C)

# The KEGS core plus our Android sound/serial files (tools/kegs-spike).
set(KEGS_SPIKE_TOOLS OFF CACHE BOOL "" FORCE)
add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../../../../.. ${CMAKE_CURRENT_BINARY_DIR}/kegs_spike)

add_library(kegsspike SHARED jni_kegs.c)
target_link_libraries(kegsspike kegs_machine jnigraphics aaudio log)
