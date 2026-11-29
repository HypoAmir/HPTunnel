# HPTunnel — Android Studio source project

HPTunnel is an Android WireGuard client source project written in Kotlin and Jetpack Compose. It is a client only: it does not provide VPN servers or bundled credentials.

## Included in this package

- Android application module with Kotlin DSL Gradle configuration.
- Android manifest, app theme, color/string resources, vector launcher artwork, and adaptive launcher icons.
- WireGuard `GoBackend` integration using the official embeddable tunnel library.
- Standard WireGuard configs use the official WireGuard backend. AmneziaWG profiles use the official upstream AmneziaWG Android tunnel module (AWG 3.1 / awg-go), including HeaderProtectionKey and other 3.x transport options.
- VPN consent flow through `VpnService.prepare()`.
- Import WireGuard configs from `.conf` files, clipboard text, or plain-text QR payloads.
- Multiple locally stored profiles, encrypted independently with AES-GCM using Android Keystore.
- Live tunnel byte counters and latest peer handshake from WireGuard backend statistics.
- User-triggered HTTPS diagnostics and sequential profile comparison. The app displays a recommendation only; it never switches to the recommended profile without the user's action.
- Unit tests for profile aggregation, score gating, and ordering.
- GitHub Actions workflow for Android SDK setup, unit tests, debug APK build, and APK artifact upload.

## AmneziaWG support (full)

AWG 3.1 is built from the official upstream source because the upstream tunnel module is not published as a Maven artifact. Before the first build, download the upstream source: on Windows PowerShell run `.\scripts\prepare-awg31.ps1`; on Git Bash/macOS/Linux run `bash scripts/prepare-awg31.sh`. Run from the project root (the directory containing `settings.gradle.kts`). The build deliberately fails if that source is missing; it never silently falls back to the older 2.3.7 parser.

- Detection: configs with AWG keys (`Jc`, `Jmin`, `Jmax`, `S1`–`S4`, `H1`–`H4`, `I1`–`I5`, and AWG 3.x fields such as `HeaderProtectionKey`, `RandomTrailers`, …) are classified as AmneziaWG.
- Connection: AmneziaWG profiles are parsed by `org.amnezia.awg.config.Config` and started on `org.amnezia.awg.backend.GoBackend` (native awg-go with obfuscation).
- Standard WireGuard profiles continue to use `com.wireguard.android.backend.GoBackend`.
- Both VPN services are declared in `AndroidManifest.xml`.
- Statistics (rx/tx/handshake) work for both backends.

Classifier unit tests cover standard WireGuard, legacy AWG 1.x/2.x parameters, and AWG 3.x parameters.

## Build toolchain

- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- Gradle distribution: 8.9 (pinned and SHA-256 verified by the included bootstrap launchers)
- JDK: 17
- Android SDK Platform: 35; Build Tools: 35.0.0
- `minSdk`: 26; `targetSdk`: 35

### Important note about the Gradle Wrapper

This archive includes `gradlew`, `gradlew.bat`, and `gradle/wrapper/gradle-wrapper.properties`. The launcher scripts bootstrap the pinned Gradle 8.9 distribution and verify its official SHA-256 before use. **The canonical Gradle `gradle-wrapper.jar` is not included in this archive.** The launchers are a bootstrap workaround, not a claim that the official wrapper JAR is present.

On a computer with internet access and JDK 17, run this once from the project root to generate the official wrapper JAR and standard scripts:

```bash
./gradlew wrapper --gradle-version 8.9
```

On Windows:

```bat
gradlew.bat wrapper --gradle-version 8.9
```

After that, the canonical wrapper files should be present under `gradle/wrapper/`. The official Gradle 8.9 wrapper JAR SHA-256 is `498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17`; verify it against Gradle's published release checksums before executing it.

### Build a debug APK

1. Open the project root folder (the folder containing `settings.gradle.kts`) in Android Studio.
2. Install JDK 17 and Android SDK Platform 35 / Build Tools 35.0.0.
3. Allow Gradle to download dependencies.
4. Run `./gradlew testDebugUnitTest` and then `./gradlew assembleDebug` (or use the Gradle tool window).
5. The debug APK, if the build succeeds, is created at `app/build/outputs/apk/debug/app-debug.apk`.

The included `.github/workflows/android-build.yml` performs these test and build steps on GitHub Actions after the project is pushed to a repository. It uses a provisioned Gradle 8.9 installation so CI does not depend on a pre-existing wrapper JAR.

## WireGuard and diagnostics notes

- WireGuard tunnel dependency is `com.wireguard.android:tunnel:1.0.20250531` from Maven Central. Java API desugaring is enabled as required by the WireGuard tunnel library.
- The WireGuard VPN service declaration follows the library's manifest contract and is not exported to other apps.
- HPTunnel is a client, not a VPN service provider. Import a valid config for a server you own or are authorized to use.
- HTTPS response-time probes are not ICMP ping. Their failure percentage is not true packet loss.
- Speed probes are approximate single-transfer HTTPS measurements against a public endpoint, not guaranteed maximum line speed. Split-tunnel configs may route those probes outside the VPN.
- Profile comparison temporarily switches between saved profiles, then attempts to restore the previously selected config. This workflow must be validated on a real device and network before relying on it.
- A production-grade ranking should use a controlled test endpoint reachable only through each VPN server, repeated at different times.
- The UI is currently English-first; complete Persian localization and RTL adaptation are not yet finished. QR support is for plain-text QR payloads containing a complete WireGuard config.

## Verification status — read before use

Static project checks were performed for archive integrity, XML well-formedness, shell-script syntax, and standalone Kotlin compilation of the pure diagnostics/ranking source files. Unit tests have been added but have **not** been executed here.

**A full Android Gradle build and physical-device test have not been completed in this environment** because this environment has no Android SDK and cannot reach the Gradle distribution/dependency repositories. Therefore no verified APK is included, and this source package must not be described as a tested release. Verify Gradle sync, `:app:testDebugUnitTest`, `:app:assembleDebug`, VPN permission flow, tunnel start/stop, profile switching/restoration, routing, and QR import on a real Android device before production use.


### UI motion
The main Home / Servers / Import / Settings content uses a soft fade-and-slide
screen transition when switching tabs. The floating navigation selection uses an
animated icy-blue capsule, a subtle icon-size spring, and a gentle label fade.
Glass cards animate size changes with a restrained spring. These are Compose UI
animations; they do not represent VPN connection progress or measured network state.
