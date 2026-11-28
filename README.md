# WiCast

Android starter project for casting media to compatible TVs and receivers.

## Included in this initial build
- Kotlin + Jetpack Compose interface.
- Google Cast SDK sender integration for direct HTTP(S) media URLs.
- Android system Cast settings shortcut for manufacturer-supported screen casting.
- SAF file picker (selection only; local network streaming is not implemented yet).
- GitHub Actions workflow to compile a debug APK.
- Browser UI demo at `demo/index.html`.

## Not yet implemented
- DLNA/UPnP discovery and AVTransport control.
- Local HTTP server for selected files (including HTTP Range support).
- Universal screen mirroring. Android screen mirroring depends on system and receiver support; a generic Chromecast media receiver does not automatically receive screen capture.
- Real-device tests across TV brands.

## Build on GitHub
1. Upload the repository contents to your GitHub repository.
2. Open Actions → Build Android APK → Run workflow.
3. Download the `WiCast-debug-apk` artifact from the completed run.

Requirements: Android API 35 build tools, JDK 17, Gradle 8.9. The workflow installs the Gradle version.

## Network notes
Phone and receiver should be on the same non-isolated Wi-Fi network. Guest Wi-Fi, VPNs and router client isolation can block discovery and playback.
