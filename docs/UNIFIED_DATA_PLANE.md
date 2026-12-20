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

The source now includes unit tests for bounded buffer reuse, suspending backpressure,
and coordinator lifecycle failure semantics. These tests are committed but have not
been run; no build or test task was started in this change set.

1. Confirm all protocol workers handle stop, process death, and VPN revocation without
   leaving duplicated TUN or socket descriptors open; static source review is not a
   substitute for device-level lifecycle tests.
2. Consolidate traffic counters and connection diagnostics behind the core.
3. Identify native packet paths that support bounded buffer reuse without introducing
   payload copies or changing upstream semantics.
4. Benchmark on representative Android devices and weak mobile networks before
   changing buffer sizes, threading, or scheduling.

## Invariants

1. Exactly one Android TUN owner and one active session token.
2. Protocol-specific handshakes and cryptography remain standards-compatible.
3. No unbounded packet queues or fallback allocations on the packet hot path.
4. No raw FD integers are passed across process boundaries.
5. The central service owns the original TUN descriptor; adapters own only their
   duplicated descriptors.
6. Existing configuration semantics, IPv4/IPv6, DNS, app filters, and routes are
   preserved.
