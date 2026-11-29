# HPTunnel profile naming and ping update

- Imported document profiles now persist the selected document's display name without its final extension. QR/paste imports keep the existing endpoint-based fallback.
- The Servers screen replaces the large compare action with a compact speed/ping icon action.
- Ping-all resolves each saved profile endpoint and uses `InetAddress.isReachable` with an 1800 ms timeout; successful latency values and unreachable results are persisted and reflected in the server list.

Note: `InetAddress.isReachable` is an ICMP/reachability probe, not a WireGuard handshake measurement. Some servers/networks block ICMP, so an unreachable result does not prove the VPN tunnel itself is unusable.

Build verification was not possible in this environment because Gradle 8.9 could not be downloaded (DNS/network resolution failure).
