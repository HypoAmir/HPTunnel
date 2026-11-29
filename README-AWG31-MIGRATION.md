# HPTunnel — AmneziaWG 3.1 engine migration

## What changed

- Removed the unofficial `com.zaneschepke:amneziawg-android:2.3.7` tunnel dependency. Its parser rejects AWG 3.x fields such as `HeaderProtectionKey`.
- Integrated the official `amnezia-vpn/amneziawg-android` tunnel module at tag `v3.1.20260814` as `:awg-tunnel`.
- Kept the standard WireGuard backend unchanged.
- The build now fails with an explicit setup message if the official AWG source is absent; it does not fall back to the incompatible parser.
- Updated Android Gradle Plugin / Gradle and CI prerequisites for the upstream native build (Go, NDK and CMake).

## First-time setup

Requirements: JDK 17, Android SDK, Git, Go 1.24+, Android NDK `27.0.12077973`, CMake `3.22.1`.

Windows (PowerShell, from the project root):

```powershell
.\scripts\prepare-awg31.ps1
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

Git Bash / macOS / Linux:

```bash
bash scripts/prepare-awg31.sh
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The project root is the directory containing `settings.gradle.kts`. The preparation step downloads the official source and submodules; it requires Git and network access to GitHub.

The preparation script fetches the official upstream source and its Git submodules at the pinned 3.1 tag. It needs network access.

## Important verification note

The project source has been migrated, but a successful build and a live connection against the user's server still need to be verified in an Android build environment. A parser accepting `HeaderProtectionKey` is necessary but does not by itself prove that the server/client keys, S1–S4 padding, MTU and peer settings match.
