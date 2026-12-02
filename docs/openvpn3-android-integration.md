# OpenVPN 3 Core integration

HPTunnel pins the official OpenVPN 3 Core source as a Git submodule at
`third_party/openvpn3`. The pinned upstream commit is:

`cff0fa4205c2d88dcb59c695f41c89fea2f254c7`

Upstream: https://github.com/OpenVPN/openvpn3

## Licensing

OpenVPN 3 Core source files declare SPDX licensing as
`MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception`.
HPTunnel should consume the MPL-2.0 option for the upstream files where
that dual license applies and retain all upstream copyright and SPDX notices.
Review each imported dependency's own license before distributing APKs.

## Android integration boundary

The official client API is `openvpn::ClientAPI::OpenVPNClient` in
`client/ovpncli.hpp`. Android integration must derive from this API and
implement `openvpn::TunBuilderBase`, mapping tunnel addresses, routes, DNS,
MTU, and the established TUN descriptor to Android `VpnService.Builder`.
The core connection loop must run on a dedicated native worker thread;
Kotlin must receive state, log, and authentication callbacks through JNI.

Do not expose a connected state until the native core reports a connected
event and the Android TUN descriptor is established. Protect the underlying
transport sockets with `VpnService.protect(fd)` to avoid routing the VPN
transport back into its own tunnel.

## Build status

This commit only pins and documents the upstream source. It does not claim
that an Android native library has been built or that OpenVPN connections work.
The next implementation step is a reproducible Android CMake/NDK build of
the core and its pinned dependencies, followed by the JNI and TUN bridge.
