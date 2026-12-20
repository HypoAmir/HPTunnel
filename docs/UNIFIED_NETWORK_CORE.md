# HPTunnel Unified Network Core

## Architecture status

HPTunnel now has one Android VPN/TUN owner: `UnifiedVpnService`. It is the only
HPTunnel service registered with the Android `VpnService` action. Protocol workers
are ordinary Android services or in-process native adapters; they no longer create
their own Android VPN interfaces.

Because Android reserves `BIND_VPN_SERVICE` for the system, workers bind to a separate
non-exported same-UID `UnifiedVpnControlService`. That bridge starts the protected
`UnifiedVpnService` and forwards the token-scoped AIDL control API. A protocol adapter:
1. requests a session and receives an opaque session token;
2. configures addresses, routes, DNS, app filters, MTU, and blocking mode through
   the same central Builder;
3. asks the service to establish the TUN and receives a duplicated
   `ParcelFileDescriptor`;
4. hands that descriptor directly to its native protocol implementation;
5. asks the central service to protect outbound sockets using transferred
   `ParcelFileDescriptor` objects (raw integer FDs are never sent across processes);
6. closes only the session identified by its token.

The central service retains the original TUN descriptor. Session tokens prevent an
old worker from accidentally closing a newer worker's TUN.

## Protocol integrations migrated to the central TUN

- **WireGuard:** the pinned official wireguard-go native `wgTurnOn` entry point receives
  the duplicated TUN FD. The Android backend's `setState` path is not used because
  it creates its own VPN interface; the pinned private native entry point is invoked
  reflectively and must be revalidated if the dependency version changes.
- **AmneziaWG:** the AmneziaWG native `awgTurnOn` entry point receives the same
  central TUN descriptor model.
- **V2Ray/Xray:** libXray still runs in the dedicated `:xray` process to isolate its
  Go runtime. It receives a duplicated descriptor through `xray.tun.fd`; socket
  protection is requested through the central service.
- **OpenVPN 3:** the JNI TUN-builder callbacks now delegate Builder operations and
  descriptor establishment to the central service. The OpenVPN service is a
  protocol worker, not a `VpnService`.

Protocol-specific cryptography, handshake, framing, and transport remain in the
standards-compatible upstream implementations. The shared core owns Android VPN
lifecycle, TUN creation, route/DNS/app policy, MTU, socket protection, and session
ownership. This is the safe way to provide one runtime without pretending the
protocol wire formats are interchangeable.

## Remaining work

## Remaining work

- Move the adapter registry and long-lived connection state out of `MainActivity` into
  an application/service-scoped owner. The UI connection entry points now delegate
  to `UnifiedNetworkCore`, but its current instance is Activity-scoped.
- Add Android instrumentation tests for worker-process death, Android VPN revocation,
  control-bridge restart, and duplicated descriptor cleanup. Unit tests cover protocol
  switching, failed stop recovery, external worker death, and stale lifecycle events;
  CI execution is still required.
- Keep `PacketBufferPool` out of the native packet hot path until an upstream backend
  exposes a safe packet-pump interface. The current native engines consume the TUN FD
  directly, so inserting a Kotlin buffer pool would require a tested packet bridge.
- Add regression coverage for imported profile families, IPv4/IPv6, DNS, include/exclude
  app policies, reconnect, stop/revoke, and simultaneous start races.
- Benchmark throughput, RTT, jitter, loss, CPU, RSS/PSS, battery, and thermal behavior
  on real Android hardware before making performance claims or tuning concurrency.

## Performance constraints

- TUN descriptors are duplicated, not packet payloads copied through Binder.
- Binder is used for control operations and socket-FD transfer, not per-packet I/O.
- No periodic network scans or automatic server switching.
- No unbounded packet queues.
- No blanket TCP-over-TCP, arbitrary batching, or silent MTU changes.
- Throughput, RTT, jitter, packet loss, CPU, RSS/PSS, battery, and thermal behavior
  must be measured on real Android devices and weak/mobile networks before claiming
  a performance gain.

## Acceptance criteria

The runtime is considered integrated when all four profile families use the same
central TUN owner, only one session can be active, routes/DNS/app policies match the
imported profile, every native descriptor has deterministic ownership, and
regression tests pass without configuration-semantic changes.
