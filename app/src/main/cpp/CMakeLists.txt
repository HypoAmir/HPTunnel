cmake_minimum_required(VERSION 3.22.1)
project(hptunnel_openvpn LANGUAGES C CXX)

if(NOT ANDROID)
    message(FATAL_ERROR "The HPTunnel OpenVPN native target must be built with the Android NDK.")
endif()

set(OPENVPN3_SOURCE_DIR "${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/openvpn3")
if(NOT EXISTS "${OPENVPN3_SOURCE_DIR}/client/ovpncli.cpp")
    message(FATAL_ERROR "Pinned OpenVPN 3 Core source is missing. Initialize Git submodules recursively.")
endif()

# vcpkg installs Android-target dependencies under this prefix. OpenVPN 3's
# bundled Findlz4.cmake uses the legacy LZ4_* variables, so populate them
# explicitly instead of allowing CMake to search the host machine.
if(DEFINED ENV{OPENVPN3_ANDROID_DEPS} AND NOT "$ENV{OPENVPN3_ANDROID_DEPS}" STREQUAL "")
    set(OPENVPN3_ANDROID_DEPS "$ENV{OPENVPN3_ANDROID_DEPS}")
    find_path(LZ4_INCLUDE_DIR
        NAMES lz4.h
        HINTS "${OPENVPN3_ANDROID_DEPS}/include"
        NO_DEFAULT_PATH
    )
    find_library(LZ4_LIBRARY
        NAMES lz4
        HINTS "${OPENVPN3_ANDROID_DEPS}/lib"
        NO_DEFAULT_PATH
    )
    if(NOT LZ4_INCLUDE_DIR OR NOT LZ4_LIBRARY)
        message(FATAL_ERROR
            "Could not locate Android LZ4 in ${OPENVPN3_ANDROID_DEPS}. "
            "Expected include/lz4.h and lib/liblz4.a.")
    endif()
endif()

# Android dependencies are supplied by vcpkg; this shim maps OpenSSL to its
# imported CMake targets without resolving host libraries.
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
    OPENVPN_PLATFORM_ANDROID
    ENABLE_EXTERNAL_PKI
)

add_core_dependencies(hptunnel_openvpn)

find_library(ANDROID_LOG_LIBRARY log REQUIRED)
target_link_libraries(hptunnel_openvpn PRIVATE ${ANDROID_LOG_LIBRARY})

set_target_properties(hptunnel_openvpn PROPERTIES
    CXX_STANDARD 20
    CXX_STANDARD_REQUIRED ON
    CXX_EXTENSIONS OFF
)
