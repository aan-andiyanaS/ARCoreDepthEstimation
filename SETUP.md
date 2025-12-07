# ARCore Depth Visualization - Setup & Deployment Guide

## Quick Start Checklist

- [ ] Android Studio Hedgehog (2023.1.1) or later installed
- [ ] Android SDK 35 installed via SDK Manager
- [ ] Physical Android device with ARCore Depth support
- [ ] Device has USB debugging enabled
- [ ] Device connected via USB cable

## Step-by-Step Setup

### 1. Environment Verification

**Check Android Studio Version:**
- Open Android Studio
- Go to **Help > About**
- Verify version is 2023.1.1 (Hedgehog) or later

**Check SDK Installation:**
- Go to **Tools > SDK Manager**
- Verify **Android SDK 35** is installed
- Ensure **Android SDK Build-Tools 35.x.x** is installed
- Ensure **Android SDK Platform-Tools** is installed

**Kotlin Plugin:**
- Go to **File > Settings > Plugins**
- Search for "Kotlin"
- Verify Kotlin plugin is installed and enabled

### 2. Device Setup

**Requirements:**
- Android 5.0 (API 24) or higher
- Google Play Services for AR installed and up-to-date
- Device supports ARCore Depth API (has depth sensor)

**Enable Developer Mode:**
1. Settings > About Phone
2. Tap "Build Number" 7 times
3. A dialog confirms "Developer Mode Enabled"

**Enable USB Debugging:**
1. Settings > System > Developer Options
2. Enable "USB Debugging"
3. Accept the prompt to allow USB debugging

**Test Device Connection:**
- Connect device via USB to your computer
- In Android Studio, verify device appears in **Run > Select Device**

### 3. Import & Build Project

**Import Project:**
1. In Android Studio: **File > Open**
2. Navigate to `ARCoreDepthEstimation` folder
3. Click **Open**
4. Wait for Gradle sync to complete (may take 2-3 minutes)

**Resolve Gradle Sync Issues:**
- If prompted to update Gradle: click **Update**
- If prompted about SDK issues: follow the on-screen suggestions
- Go to **Tools > SDK Manager** and install any suggested SDKs

**Build the Project:**
1. Go to **Build > Clean Project**
2. Go to **Build > Rebuild Project**
3. Verify "Build successful" in the Build window

### 4. Deploy to Device

**Using Android Studio (Recommended):**
1. Connect physical device via USB
2. Click **Run** (▶️ icon) in Android Studio
3. A dialog appears: "Select Deployment Target"
4. Select your connected device
5. Click **OK**
6. App builds and deploys (takes 30-60 seconds)
7. App launches on device automatically

**Using Command Line (Alternative):**
```bash
cd ARCoreDepthEstimation
./gradlew installDebug
adb shell am start -n com.example.arcordepth/.DepthVisualizationActivity
```

### 5. First Run

**On Device:**
1. App launches with a black screen
2. Popup: "Grant camera permission?" → Tap **Allow**
3. Screen shows depth visualization overlay
4. Status text shows: "Depth Supported: ON"
5. Move device around — depth data initializes
6. Once tracking is good: "Depth Available: YES"
7. Objects appear as grayscale overlay:
   - **White** = close to camera
   - **Black** = far from camera

---

## Device Compatibility

### Devices with Known Depth API Support

| Device | Sensor Type | Notes |
|--------|-------------|-------|
| Google Pixel 5, 6, 7, 8, 9 | ToF | Full support |
| Samsung Galaxy S21+ | ToF | Full support |
| Samsung Galaxy S22+ | ToF | Full support |
| OnePlus 12 | ToF | Full support |
| Xiaomi 14 Pro | ToF | Full support |
| OPPO Find X | ToF | Full support |
| Any device with ARCore 1.20+ | Varies | Check ARCore availability |

### Check Your Device's Depth Support

1. Open Google Play Store app on device
2. Search for "Google Play Services for AR"
3. Tap it → view full details
4. Under "About this app" → "Supported features"
5. Look for "com.google.ar.core.depth" — if listed, depth is supported

Alternatively, use the [ARCore Service Status Tool](https://developers.google.com/ar/distribute/ar-core)

---

## Troubleshooting

### Issue: "App not installed. Failure"

**Solution:**
```bash
# Clear app data and retry
adb uninstall com.example.arcordepth
./gradlew installDebug
```

### Issue: "INSTALL_FAILED_INSUFFICIENT_STORAGE"

**Solution:**
- Free up at least 100MB on device storage
- Uninstall unused apps
- Clear cache: Settings > Storage > Cache

### Issue: "com.google.ar.core is not installed"

**Solution:**
- Open Google Play Store on device
- Search "Google Play Services for AR"
- Tap **Install** or **Update**
- Wait for installation to complete

### Issue: App Shows "Depth Supported: OFF"

**Possible Causes:**
1. Device doesn't support Depth API
   - Try the device compatibility check above
   - Consider testing on a different device

2. ARCore version is outdated
   - Update Google Play Services for AR via Play Store
   - Wait 24 hours and retry (Google Play updates take time)

3. Need newer ARCore library
   - In `app/build.gradle.kts`, update:
     ```kotlin
     implementation("com.google.ar:core:1.50.0")  // Latest version
     ```
   - Rebuild and redeploy

### Issue: App Crashes on Startup

**Check Logcat:**
1. In Android Studio: **View > Tool Windows > Logcat**
2. Filter by package name: `com.example.arcordepth`
3. Look for red/pink error lines
4. Common issues:
   - Missing ARCore installation
   - Camera permission denied
   - Unsupported Android version

**If Permission Error:**
```
PermissionDenied: CAMERA permission not granted
```
- Uninstall app: `adb uninstall com.example.arcordepth`
- Reinstall and grant permission when prompted

### Issue: Black Screen / No Depth Overlay

**Cause:** ARCore is initializing or device tracking is unstable

**Solution:**
- Move device slowly around the room (recommended: 1-2 meters of movement)
- Allow 5-10 seconds for ARCore to initialize
- Ensure adequate lighting (not too dark or too bright)
- Watch logcat for messages like:
  ```
  Depth Available: YES
  ```

### Issue: Device Not Recognized by Android Studio

**Solution:**
1. Install ADB drivers:
   - Windows: Download from device manufacturer's website
   - Mac/Linux: Usually automatic

2. Verify connection:
   ```bash
   adb devices
   ```
   Should list your device

3. Restart ADB daemon:
   ```bash
   adb kill-server
   adb start-server
   ```

4. Reconnect USB cable and try again

---

## Development Tips

### Monitor App Performance

Use Android Profiler:
1. **View > Tool Windows > Profiler**
2. Select your device and process
3. Monitor:
   - **CPU**: Depth processing load
   - **Memory**: Bitmap allocations
   - **Frames**: Rendering smoothness

### Enable Verbose Logging

In `DepthVisualizationActivity.kt`, ARCore operations are logged with the tag `"DepthVisualization"`:

```bash
adb logcat | grep DepthVisualization
```

### Adjust Depth Visualization Range

In `DepthVisualizationActivity.kt`, modify these constants:
```kotlin
const val NEAR_METERS = 0.3f  // Minimum depth (30 cm)
const val FAR_METERS = 5.0f   // Maximum depth (5 m)
```

For example, to visualize closer objects:
```kotlin
const val NEAR_METERS = 0.1f  // 10 cm
const val FAR_METERS = 2.0f   // 2 m
```

### Custom Color Maps

In `DepthUtils.kt`, the `depthToHeatmapColor()` function provides a blue→green→red heat map. Uncomment and use in `processDepthImage()`:

```kotlin
// Instead of:
depthBuffer[bufferIndex] = Color.argb(255, gray, gray, gray)

// Use:
val normalized = ...  // (already computed)
depthBuffer[bufferIndex] = DepthUtils.depthToHeatmapColor(normalized)
```

---

## Building a Release APK

```bash
# Build release APK (requires signed keystore)
./gradlew assembleRelease

# Output: app/release/app-release.apk
adb install app/release/app-release.apk
```

For Play Store distribution, you'll need to sign the APK with your release keystore. See [Android App Signing Guide](https://developer.android.com/studio/publish/app-signing).

---

## Next Steps

1. **Extend the App:**
   - Add custom depth filtering (bilateral, median)
   - Implement 3D mesh reconstruction from depth
   - Add depth-based object segmentation

2. **Optimize Performance:**
   - Downsample depth image for faster processing
   - Use OpenGL for GPU-accelerated rendering
   - Profile and reduce memory allocations

3. **Deploy to Play Store:**
   - Sign APK with release keystore
   - Create Play Store listing
   - Add screenshots showing depth visualization

---

## Support & Resources

- **Google ARCore Documentation**: https://developers.google.com/ar/develop/java/depth
- **Android Developer Docs**: https://developer.android.com
- **Kotlin Documentation**: https://kotlinlang.org/docs
- **Stack Overflow**: Tag questions with `android`, `arcore`, `depth-api`

---

## Version Compatibility

| Component | Version | Notes |
|-----------|---------|-------|
| Android Studio | 2023.1.1+ | Hedgehog or later |
| Android SDK | 35 | compileSdkVersion |
| Kotlin | 1.9.10 | JVM target 1.8 |
| ARCore | 1.42.0+ | Automatic Depth Mode |
| Min Android API | 24 | Android 5.0+ |
| Target Android API | 35 | Android 15 |

---

**Last Updated:** December 7, 2025  
**Status:** ✅ Production Ready
