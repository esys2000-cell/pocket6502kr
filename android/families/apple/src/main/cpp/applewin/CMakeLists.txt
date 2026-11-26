# libpocket6502.so: AppleWin-audetto plus our Android glue (this folder).
# Built from ../CMakeLists.txt, which also sets the 16KB page alignment.

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
option(POCKET6502_BUNDLE_ROMS "Embed AppleWin ROM resources" ON)

# AppleWin's source, passed in by Gradle (families/apple/build.gradle.kts).
if(NOT EXISTS "${APPLEWIN_SRC}/source")
  message(FATAL_ERROR "AppleWin source not found at '${APPLEWIN_SRC}'. Run tools/fetch-engines.sh.")
endif()

# Disable networking
set(ENABLE_NETWORKING OFF CACHE BOOL "" FORCE)

# Suppress warnings
add_compile_options(-Wno-multichar -Wno-switch -Wno-unused-variable -Wno-unused-but-set-variable -Werror=return-type)

# Include AppleWin source root
include_directories(${APPLEWIN_SRC}/source)

# --- libyaml ---
add_subdirectory(${APPLEWIN_SRC}/libyaml ${CMAKE_CURRENT_BINARY_DIR}/libyaml)

# --- zlib ---
add_subdirectory(${APPLEWIN_SRC}/zlib ${CMAKE_CURRENT_BINARY_DIR}/zlib)

# --- minizip ---
add_subdirectory(${APPLEWIN_SRC}/minizip ${CMAKE_CURRENT_BINARY_DIR}/minizip)

# --- resources ---
if(POCKET6502_BUNDLE_ROMS)
  # Bundled flavor: AppleWin ROMs embedded as C arrays via xxd.
  add_subdirectory(${APPLEWIN_SRC}/resource ${CMAKE_CURRENT_BINARY_DIR}/resource)
  set(POCKET6502_RESOURCE_INCLUDE ${CMAKE_CURRENT_BINARY_DIR}/resource)
else()
  # Play flavor: preserve only non-ROM charset resources needed by the core.
  # No system, video, disk-controller, or HDD firmware bytes are embedded.
  set(PLAY_CHARSET82_CPP ${CMAKE_CURRENT_BINARY_DIR}/play_CHARSET82.cpp)
  set(PLAY_CHARSET8M_CPP ${CMAKE_CURRENT_BINARY_DIR}/play_CHARSET8M.cpp)
  set(PLAY_CHARSET8C_CPP ${CMAKE_CURRENT_BINARY_DIR}/play_CHARSET8C.cpp)
  add_custom_command(
    OUTPUT ${PLAY_CHARSET82_CPP}
    COMMAND xxd -i CHARSET82.bmp > ${PLAY_CHARSET82_CPP}
    DEPENDS ${APPLEWIN_SRC}/resource/CHARSET82.bmp
    WORKING_DIRECTORY ${APPLEWIN_SRC}/resource
  )
  add_custom_command(
    OUTPUT ${PLAY_CHARSET8M_CPP}
    COMMAND xxd -i CHARSET8M.bmp > ${PLAY_CHARSET8M_CPP}
    DEPENDS ${APPLEWIN_SRC}/resource/CHARSET8M.bmp
    WORKING_DIRECTORY ${APPLEWIN_SRC}/resource
  )
  add_custom_command(
    OUTPUT ${PLAY_CHARSET8C_CPP}
    COMMAND xxd -i CHARSET8C.bmp > ${PLAY_CHARSET8C_CPP}
    DEPENDS ${APPLEWIN_SRC}/resource/CHARSET8C.bmp
    WORKING_DIRECTORY ${APPLEWIN_SRC}/resource
  )
  add_library(apple2roms STATIC
    play_resources.cpp
    ${PLAY_CHARSET82_CPP}
    ${PLAY_CHARSET8M_CPP}
    ${PLAY_CHARSET8C_CPP}
  )
  target_include_directories(apple2roms PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${APPLEWIN_SRC}/resource
  )
  set(POCKET6502_RESOURCE_INCLUDE ${CMAKE_CURRENT_SOURCE_DIR})
endif()

# --- libwindows (Win32 API stubs) ---
add_subdirectory(${APPLEWIN_SRC}/source/linux/libwindows ${CMAKE_CURRENT_BINARY_DIR}/libwindows)

# --- appleii core library ---
add_subdirectory(${APPLEWIN_SRC}/source ${CMAKE_CURRENT_BINARY_DIR}/appleii_source)

# Replace audetto's queue-only portable keyboard with the Android physical
# keyboard backend without modifying the external AppleWin checkout.
get_target_property(APPLEII_SOURCES appleii SOURCES)
list(FILTER APPLEII_SOURCES EXCLUDE REGEX "linux/duplicates/Keyboard\\.cpp$")
set_property(TARGET appleii PROPERTY SOURCES "${APPLEII_SOURCES}")
target_sources(appleii PRIVATE
  ${CMAKE_CURRENT_SOURCE_DIR}/android_keyboard.cpp
  ${CMAKE_CURRENT_SOURCE_DIR}/android_keyboard_state.cpp
)

# --- common2 (frame abstraction, speed control) ---
add_subdirectory(${APPLEWIN_SRC}/source/frontends/common2 ${CMAKE_CURRENT_BINARY_DIR}/common2)

# --- JNI bridge ---
add_library(pocket6502 SHARED
  android_rom_store.cpp
  android_paddle.cpp
  jni_lifecycle.cpp
  jni_input.cpp
  jni_audio.cpp
  jni_frame.cpp
  jni_disks.cpp
  autostart.cpp
)

if(POCKET6502_BUNDLE_ROMS)
  target_compile_definitions(pocket6502 PRIVATE POCKET6502_BUNDLE_ROMS=1)
else()
  target_compile_definitions(pocket6502 PRIVATE POCKET6502_BUNDLE_ROMS=0)
endif()

target_link_libraries(pocket6502
  common2
  appleii
  apple2roms
  windows
  yaml
  minizip
  z
  log
  android
  jnigraphics
  sound::pocketsound
)

target_include_directories(pocket6502 PRIVATE
  ${CMAKE_CURRENT_SOURCE_DIR}/../common
  ${APPLEWIN_SRC}/source
  ${APPLEWIN_SRC}/resource
  ${APPLEWIN_SRC}/source/linux
  ${APPLEWIN_SRC}/source/linux/libwindows
  ${APPLEWIN_SRC}/source/frontends
  ${APPLEWIN_SRC}/source/frontends/common2
  ${POCKET6502_RESOURCE_INCLUDE}
  ${CMAKE_CURRENT_BINARY_DIR}/common2
)
