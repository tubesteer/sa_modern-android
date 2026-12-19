# Android dependencies for port/linux/CMakeLists.txt (no pkg-config on Android)

set(GTASA_SDL2_DIR "" CACHE PATH "Path to SDL2 >= 2.30 source directory")
if(NOT GTASA_SDL2_DIR OR NOT EXISTS "${GTASA_SDL2_DIR}/CMakeLists.txt")
  message(FATAL_ERROR "GTASA_SDL2_DIR must point to SDL2 (>= 2.30) source directory (got '${GTASA_SDL2_DIR}')")
endif()

set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST OFF CACHE BOOL "" FORCE)
set(SDL_TESTS OFF CACHE BOOL "" FORCE)
add_subdirectory("${GTASA_SDL2_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/sdl2" EXCLUDE_FROM_ALL)

if(NOT TARGET SDL2::SDL2)
  message(FATAL_ERROR "Expected target SDL2::SDL2 from ${GTASA_SDL2_DIR}")
endif()

if(NOT TARGET PkgConfig::SDL2)
  add_library(PkgConfig::SDL2 INTERFACE IMPORTED)
  target_link_libraries(PkgConfig::SDL2 INTERFACE SDL2::SDL2)
endif()
set(SDL2_FOUND TRUE)

# Header-only Ogg/Vorbis for AEVorbisDecoder.h & stubs/vorbis_null.c (Tahap A).
# Full libogg/libvorbis linking is wired in Tahap D.
set(GTASA_VORBIS_INCLUDE_DIR "" CACHE PATH "Isolated directory containing ogg/ and vorbis/ headers")
if(GTASA_VORBIS_INCLUDE_DIR AND EXISTS "${GTASA_VORBIS_INCLUDE_DIR}/vorbis/vorbisfile.h")
  include_directories(SYSTEM "${GTASA_VORBIS_INCLUDE_DIR}")
  message(STATUS "Android: using Vorbis headers from ${GTASA_VORBIS_INCLUDE_DIR}")
endif()

# Stage A: audio & vorbis linking disabled (will be wired in Stage D).
set(OPENAL_FOUND FALSE)
set(VORBISFILE_FOUND FALSE)
set(FFMPEG_FOUND FALSE)
set(FFMPEG_AUDIO_FOUND FALSE)
set(VULKAN_FOUND FALSE)
