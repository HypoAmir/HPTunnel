# HPTunnel Unified Data Plane

## Central TUN milestone

The application now uses a single `UnifiedVpnService` as the Android VPN/TUN owner.
WireGuard, AmneziaWG, V2Ray/Xray, and OpenVPN 3 have been moved behind that owner:

- WireGuard and AmneziaWG pass a duplicated TUN descriptor directly to their native
  Go entry points.
- Xray receives a duplicated descriptor through `xray.tun.fd` in its isolated
  `:xray` process.
- OpenVPN 3's JNI Builder callbacks delegate address, route, DNS, MTU, and TUN
  establishment operations to the central service.

Workers bind to a private same-UID control bridge because Android's
`BIND_VPN_SERVICE` permission is system-only. The bridge starts the protected VPN
service and forwards session-scoped control operations. The TUN's original
descriptor stays owned by the central service. Protocol workers
receive duplicates and close their own copies deterministically. Socket protection
transfers a duplicated `ParcelFileDescriptor` across Binder; raw integer file
descriptor values are never treated as cross-process handles.

Binder is used for session setup, route configuration, TUN descriptor transfer,
socket protection, and teardown. It is not in the packet hot path. Packet payloads
are not copied through Binder.

## PacketBufferPool

A fixed-capacity `PacketBufferPool` primitive is present for future code paths that
can consume reusable buffers safely:

- 48 direct ByteBuffers of 16 KiB by default.
- No allocation on acquire.
- Immediate non-blocking `tryAcquire() == null` when exhausted.
- Suspending `acquire()` for coroutine packet pumps, providing bounded backpressure
  without allocating fallback buffers.
- Idempotent lease return and basic usage counters.

The pool is currently a standalone primitive and is **not wired into the native
WireGuard, AmneziaWG, Xray, or OpenVPN packet loops**. It therefore must not be
credited with reducing current app CPU, RAM, or latency. Its default reservation
would be about 768 KiB if instantiated; it is not instantiated by the current
connection path.

## Remaining data-plane work

The UI connection methods now enter through `UnifiedNetworkCore`. Its protocol adapters
bridge the existing native workers; the core serializes start, switch, stop, and stats
operations. WireGuard, AmneziaWG, V2Ray, and OpenVPN now tag their central TUN session
with a protocol identity. Worker Binder death and Android VPN revocation are reported
back to the coordinator, and pending worker callbacks are released on worker death.

Unit tests cover coordinator switching, stop failures, external worker death, and stale
events. They still require a successful CI run. Android instrumentation and real-device
validation have not been completed.

## Remaining data-plane work

1. Move the coordinator and its adapters from Activity scope to a long-lived application
   or service scope so Activity recreation cannot discard the in-memory session state.
2. Add device-level checks for worker process death, VPN revocation, control-bridge
   restart, and deterministic cleanup of every duplicated TUN/socket descriptor.
3. `PacketBufferPool` remains a standalone primitive. Native backends currently read and
   write the TUN descriptor directly; a Kotlin pool cannot be inserted safely without
   introducing a packet bridge and validating that each upstream backend supports it.
4. Benchmark throughput, RTT, jitter, packet loss, CPU, memory, battery, and thermals on
   real Android devices and weak mobile networks before claiming performance gains.

## Invariants

1. Exactly one Android TUN owner and one active session token.
2. Protocol-specific handshakes and cryptography remain standards-compatible.
3. No unbounded packet queues or fallback allocations on the packet hot path.
4. No raw FD integers are passed across process boundaries.
5. The central service owns the original TUN descriptor; adapters own only their
   duplicated descriptors.
6. Existing configuration semantics, IPv4/IPv6, DNS, app filters, and routes are
   preserved.
