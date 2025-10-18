KostasPlayer - Android Studio project (minimal)
----------------------------------------------
- App name: KostasPlayer
- Min SDK: 29 (Android 10)
- Uses AndroidX Media3 (media3-exoplayer & media3-ui) v1.7.1 (stable as of May 16, 2025)
- Features:
  * Open video from device (file picker)
  * Play / Pause
  * Step forward/backward one frame (approx.) based on detected FPS or default 30fps
- To open:
  1. Import the project folder into Android Studio (preferably Android Studio Flamingo or later)
  2. Let Gradle sync
  3. Run on a device (emulator may need video file access)
- Notes:
  * Frame stepping uses seek +/- frame duration. For perfect per-frame accuracy, results depend on codec/container and device.
  * We attempt to read frame rate via MediaMetadataRetriever; if unavailable, fallback to 30 fps.
