# OpenVPN 3 Core on Android

The Android app now has a first native build target for the pinned OpenVPN 3 Core revision.

## Source and dependencies

- Core source: `third_party/openvpn3` (Git submodule, pinned in the parent repository).
- Native build: Android NDK + CMake 3.22.1, C++20.
- Android ABI in this first milestone: `arm64-v8a`.
- Third-party native dependencies: Asio, fmt, LZ4, and OpenSSL, resolved for the Android target through the vcpkg manifest at `app/src/main/cpp/vcpkg.json`.

CI installs those dependencies for the `arm64-android` triplet and passes the target package prefix to Gradle through `OPENVPN3_ANDROID_DEPS`. The CMake helper in `app/src/main/cpp/cmake/FindPkgConfig.cmake` deliberately maps OpenVPN 3's OpenSSL pkg-config lookup to the Android-target OpenSSL CMake package; it does not search host OpenSSL libraries.

## Native smoke test

`OpenVpnNative.nativeCorePlatform()` calls the OpenVPN 3 Core API through JNI. This checks that the C++ core can be linked into the Android shared library and loaded by the app.

## Not implemented yet

This milestone does **not** establish a VPN session. The next implementation steps are:

1. Implement the `OpenVPNClient` subclass and forward events/logs safely to Kotlin.
2. Implement the `TunBuilderBase` callbacks with Android `VpnService.Builder` (addresses, routes, DNS, MTU, and TUN fd).
3. Protect the OpenVPN transport socket using `VpnService.protect(fd)`.
4. Add worker-thread lifecycle, credentials, profile import, disconnect handling, and session statistics.
5. Exercise a real `.ovpn` profile on a device.

The OpenVPN 3 client API documents that `connect()` is a blocking session call intended for a worker thread; `stop()` can be called asynchronously from another thread. The TUN builder's `tun_builder_establish()` callback transfers ownership of the established TUN file descriptor to the core.
