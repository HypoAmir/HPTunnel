# HPTunnel — protocol engine selection update

This update adds a per-profile tunnel-engine selector:

- **AUTO**: uses the existing AmneziaWG parameter detection. Profiles with explicit AWG parameters go to the AmneziaWG backend; other profiles go to standard WireGuard.
- **WIREGUARD**: forces the official WireGuard userspace backend.
- **AMNEZIAWG**: forces the bundled AmneziaWG/awg-go backend even when the imported profile has no visible AWG-only keys.

The selection is saved separately for each encrypted profile. Existing profiles default to AUTO, so previously working WireGuard profiles retain their previous behavior. The profile-comparison workflow also honors each profile's selected engine and restores the original profile using its saved engine.

The connection error now identifies which engine failed and includes the parser/backend error message.

## Important test status

The source-level protocol resolver was compiled with Kotlin and four selection checks passed. A full Android Gradle build and real VPN handshake test could not be run in this environment because the Gradle 8.9 distribution could not be downloaded (DNS/network unavailable). Therefore this archive is a source-project update, **not a verified APK**. The AMNEZIAWG override must still be tested on the target phone against the user's server.


## v0.2.1 – AmneziaWG parse diagnostics

- AmneziaWG `BadConfigException` is now converted into a structured message containing section, field, and reason.
- The offending value is deliberately redacted so private/preshared keys are never shown in the UI.
- Parser failures and backend-start failures are now reported separately.
- Build verification was not possible in this environment because Gradle distribution download failed (DNS/network unavailable).
