# HPTunnel Unified Network Core

## Goal

Move HPTunnel toward one Android VPN runtime with one TUN owner, one connection
lifecycle, one routing/DNS policy, one traffic-accounting model, and shared resource
management. Existing profile formats remain supported: WireGuard, AmneziaWG, V2Ray,
and OpenVPN.

## Important protocol boundary

"One core" does not mean pretending that the protocols have identical wire formats.
Each protocol still requires its own standards-compatible handshake, cryptographic
state machine, framing, and compatibility handling. Those pieces are protocol
adapters inside the unified runtime; they are not four user-facing VPN products or
four independently managed app-level VPN sessions.

The common core owns everything that can safely be shared:
- exactly one active HPTunnel session and its lifecycle;
- the Android VPN-service/TUN ownership model;
- app inclusion/exclusion policy;
- DNS and MTU policy;
- route installation and cleanup;
- common traffic counters, status, diagnostics, and resource policy;
- bounded buffers, backpressure, and cancellation.

## Current repository baseline

The feature/openvpn3-server-redesign baseline still has separate integration paths:
- WireGuard and AmneziaWG use their respective Go backends through WireGuardController;
- V2Ray is declared as a separate VpnService and uses the libXray binding;
- OpenVPN has its own VpnService and native OpenVPN 3 JNI integration.

Therefore, the current application is not yet a unified network runtime. The first
commit on feature/unified-network-core introduces UnifiedNetworkCore as the
lifecycle contract only. It is intentionally not wired into the UI or connection
flows yet; claiming otherwise would be misleading and could interrupt working
connections.

## Migration sequence

1. **Contract and invariants** — define the shared lifecycle, protocol identifiers,
   common options, status, and statistics. Keep current connection paths unchanged.
2. **Single VPN-service owner** — move TUN creation, route/DNS/app policy, foreground
   notification, and descriptor lifetime into one HPTunnel service.
3. **Protocol adapters** — migrate each existing protocol integration behind the
   adapter contract. An adapter may perform only protocol-specific parsing,
   handshake, encryption, and encapsulation; it must not create a second VPN TUN.
4. **Shared data path** — unify packet scheduling, bounded buffer pools, backpressure,
   cancellation, and counters where the underlying protocol APIs permit it.
5. **Performance validation** — benchmark on real Android devices and weak/mobile
   networks: CPU, RSS/PSS, battery drain, throughput, RTT, jitter, packet loss,
   reconnect time, and thermal behavior.
6. **Retire old paths** — remove legacy services only after parity tests pass for all
   supported profile types and Android API levels.

## Performance rules

- No periodic network scans or aggressive automatic server switching.
- No unbounded queues; every packet queue must have a documented capacity and
  backpressure behavior.
- Avoid copying packet payloads where the native API permits safe buffer reuse.
- Do not enable TCP-over-TCP or arbitrary packet batching as a blanket optimization.
- Do not change user MTU or DNS silently; apply validated profile/user settings.
- Measure before tuning. A lower ping cannot be guaranteed by client-side code when
  the bottleneck is the carrier, route, server, or radio link.

## Acceptance criteria

The unified runtime is ready only when:
- all four profile families connect through the same VPN-service/TUN owner;
- only one VPN session can be active;
- app routing, DNS, IPv4/IPv6, and disconnect cleanup are consistent;
- traffic counters agree with independent measurements;
- existing configuration files retain their semantics;
- regression tests and Android builds pass;
- performance comparisons show no material regression and document gains honestly.
