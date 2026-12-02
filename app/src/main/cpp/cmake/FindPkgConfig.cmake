# OpenVPN 3 uses pkg_search_module for TLS dependency discovery. Android
# builds use vcpkg's target-aware CMake package instead of host pkg-config.
include_guard(GLOBAL)

set(PkgConfig_FOUND TRUE)
set(PKG_CONFIG_FOUND TRUE)

function(pkg_search_module prefix)
    cmake_parse_arguments(PC "REQUIRED;QUIET;IMPORTED_TARGET" "" "" ${ARGN})

    if(prefix STREQUAL "OpenSSL")
        find_package(OpenSSL REQUIRED)
        set(${prefix}_FOUND TRUE PARENT_SCOPE)
        if(PC_IMPORTED_TARGET AND NOT TARGET PkgConfig::OpenSSL)
            add_library(PkgConfig::OpenSSL INTERFACE IMPORTED)
            target_link_libraries(PkgConfig::OpenSSL INTERFACE OpenSSL::SSL OpenSSL::Crypto)
        endif()
        return()
    endif()

    message(FATAL_ERROR "Unsupported pkg-config module requested by OpenVPN 3: ${prefix}")
endfunction()
