cmake_minimum_required(VERSION 3.22.1)
project(hptunnel_openvpn LANGUAGES C CXX)

if(NOT ANDROID)
    message(FATAL_ERROR "The HPTunnel OpenVPN native target must be built with the Android NDK.")
endif()

set(OPENVPN3_SOURCE_DIR "${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/openvpn3")
if(NOT EXISTS "${OPENVPN3_SOURCE_DIR}/client/ovpncli.cpp")
    message(FATAL_ERROR "Pinned OpenVPN 3 Core source is missing. Initialize Git submodules recursively.")
endif()

# OpenVPN 3 ships Findlz4.cmake, which expects these legacy variables.
# The CI workflow discovers the real Android-target files inside vcpkg's
# installed tree and exports their exact paths; do not assume a config package
# exists (the vcpkg port's usage file alone does not guarantee one is present).
if(NOT DEFINED ENV{OPENVPN3_LZ4_INCLUDE_DIR} OR
   NOT EXISTS "$ENV{OPENVPN3_LZ4_INCLUDE_DIR}/lz4.h")
    message(FATAL_ERROR
        "Android LZ4 header was not found. Check the vcpkg discovery step.")
endif()
if(NOT DEFINED ENV{OPENVPN3_LZ4_LIBRARY} OR
   NOT EXISTS "$ENV{OPENVPN3_LZ4_LIBRARY}")
    message(FATAL_ERROR
        "Android LZ4 library was not found. Check the vcpkg discovery step.")
endif()
set(LZ4_INCLUDE_DIR "$ENV{OPENVPN3_LZ4_INCLUDE_DIR}" CACHE PATH "Android LZ4 include directory" FORCE)
set(LZ4_LIBRARY "$ENV{OPENVPN3_LZ4_LIBRARY}" CACHE FILEPATH "Android LZ4 library" FORCE)

list(PREPEND CMAKE_MODULE_PATH
    "${CMAKE_CURRENT_LIST_DIR}/cmake"
    "${OPENVPN3_SOURCE_DIR}/cmake"
)

include("${OPENVPN3_SOURCE_DIR}/cmake/findcoredeps.cmake")

add_library(hptunnel_openvpn SHARED
    "${OPENVPN3_SOURCE_DIR}/client/ovpncli.cpp"
    "${OPENVPN3_SOURCE_DIR}/openvpn/openssl/xkey/xkey_provider.c"
    "${OPENVPN3_SOURCE_DIR}/openvpn/openssl/xkey/xkey_helper.c"
    "openvpn_jni.cpp"
)

target_include_directories(hptunnel_openvpn PRIVATE
    "${OPENVPN3_SOURCE_DIR}"
    "${OPENVPN3_SOURCE_DIR}/client"
)

target_compile_definitions(hptunnel_openvpn PRIVATE
    ENABLE_EXTERNAL_PKI
)

# OpenVPN 3 upstream adds a bare pthread library whenever UNIX is true.
# Android's bionic exposes pthread APIs through libc; NDK has no libpthread.
# Suppress only that generic upstream branch while configuring dependencies.
set(_HPTUNNEL_SAVED_UNIX "${UNIX}")
set(UNIX FALSE)
add_core_dependencies(hptunnel_openvpn)
set(UNIX "${_HPTUNNEL_SAVED_UNIX}")
unset(_HPTUNNEL_SAVED_UNIX)

find_library(ANDROID_LOG_LIBRARY log REQUIRED)
# OpenVPN 3 findcoredeps.cmake uses the plain signature for this target.
# Keep this call plain as well; CMake forbids mixing signatures per target.
target_link_libraries(hptunnel_openvpn ${ANDROID_LOG_LIBRARY})

set_target_properties(hptunnel_openvpn PROPERTIES
    CXX_STANDARD 20
    CXX_STANDARD_REQUIRED ON
    CXX_EXTENSIONS OFF
)
