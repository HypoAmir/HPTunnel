# HPTunnel Unified Data Plane

This milestone adds the first concrete, bounded-memory primitive for the shared
packet path: a fixed-capacity packet buffer pool.

## PacketBufferPool

- Preallocates a fixed number of direct ByteBuffers (48 x 16 KiB by default).
- Acquiring a buffer never allocates a new buffer.
- Exhaustion is explicit (tryAcquire returns null), allowing the packet reader
  to pause or wait instead of growing memory usage.
- Each lease returns its buffer exactly once.
- A snapshot exposes capacity, in-use buffers, successful acquisitions, returns,
  and exhaustion events for profiling.

The default pool reserves approximately 768 KiB of direct memory per active core.
This is a starting point, not a universal optimum; device and workload benchmarks
must determine the final capacity and size.

## Why this is not yet the complete data plane

The current protocol integrations own their packet loops and VPN interfaces:
- WireGuard/AmneziaWG create their tunnel through their respective Go backends.
- V2Ray runs through the libXray service in a separate process.
- OpenVPN 3 calls back into its service to create and establish a TUN descriptor.

A shared pool alone cannot make these paths share one TUN. Each adapter must be
changed to consume/produce packets through the same bounded pipeline, and each
native runtime must be proven able to use the centrally owned descriptor. The
next migration step is to move TUN creation and route policy into a single
VpnService, then port adapters one at a time behind regression tests.

## Required invariants

1. One active VPN session and one Android TUN owner.
2. Protocol-specific handshakes and cryptography remain standards-compatible.
3. No unbounded packet queues or fallback allocations on the hot path.
4. Pool exhaustion applies backpressure; it must not silently drop packets.
5. Every native descriptor has a single documented owner and deterministic close.
6. Existing config semantics, IPv4/IPv6 behavior, DNS, app filters, and routes are
   preserved before old services are removed.
