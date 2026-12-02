# OpenVPN 3 uses pkg_search_module for TLS dependency discovery. Android
# builds use vcpkg's target-aware CMake package instead of host pkg-config.
include_guard(GLOBAL)

set(PkgConfig_FOUND TRUE)
set(PKG_CONFIG_FOUND TRUE)

function(pkg_search_module prefix)
    cmake_parse_arguments(PC "REQUIRED;QUIET;IMPORTED_TARGET" "" "" ${ARGN})

    if(prefix STREQUAL "OpenSSL")
        # FindOpenSSL otherwise searches the host filesystem because this
        # project consumes vcpkg's Android libraries without its toolchain file.
        foreach(required_var
                OPENVPN3_OPENSSL_INCLUDE_DIR
                OPENVPN3_OPENSSL_CRYPTO_LIBRARY
                OPENVPN3_OPENSSL_SSL_LIBRARY)
            if(NOT DEFINED ENV{${required_var}} OR "$ENV{${required_var}}" STREQUAL "")
                message(FATAL_ERROR "Missing Android OpenSSL path: ${required_var}")
            endif()
        endforeach()
        set(OPENSSL_INCLUDE_DIR "$ENV{OPENVPN3_OPENSSL_INCLUDE_DIR}" CACHE PATH "Android OpenSSL include directory" FORCE)
        set(OPENSSL_CRYPTO_LIBRARY "$ENV{OPENVPN3_OPENSSL_CRYPTO_LIBRARY}" CACHE FILEPATH "Android OpenSSL crypto library" FORCE)
        set(OPENSSL_SSL_LIBRARY "$ENV{OPENVPN3_OPENSSL_SSL_LIBRARY}" CACHE FILEPATH "Android OpenSSL SSL library" FORCE)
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
