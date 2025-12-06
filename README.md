# ARCore Depth Estimation Visualization

A production-ready Android Studio project demonstrating **real-time depth estimation visualization** using **ARCore's Depth API** on Android phones with depth sensor support (including Time-of-Flight/ToF sensors).

## Overview

This application captures depth data from the ARCore Depth API, processes 16-bit depth images, and renders them in real-time as a grayscale overlay on the screen. Objects closer to the camera appear **white**, while objects farther away appear **darker/black**, providing an intuitive visual representation of the scene's depth information.

### Key Features

- ✅ Full ARCore Depth API integration (Automatic mode)
- ✅ Real-time 16-bit depth image acquisition and processing
- ✅ Grayscale depth visualization (near = white, far = black)
- ✅ Proper runtime permission handling for Android 6.0+
- ✅ Session lifecycle management (resume/pause/destroy)
- ✅ Error handling and user-friendly dialogs
- ✅ Status and informational UI overlay
- ✅ Optimized buffer reuse to minimize memory allocations
- ✅ Kotlin with full null-safety
- ✅ Device capability checks (ARCore & Depth features required)

---

## Project Structure

```
ARCoreDepthEstimation/
├── settings.gradle.kts                    # Gradle settings
├── build.gradle.kts                       # Top-level build config
├── app/
│   ├── build.gradle.kts                   # App module dependencies & config
│   ├── proguard-rules.pro                 # ProGuard rules
│   ├── AndroidManifest.xml                # App manifest (permissions, features)
│   └── src/main/
│       ├── java/com/example/arcordepth/
│       │   ├── DepthVisualizationActivity.kt    # Main activity (ARCore lifecycle & depth processing)
│       │   ├── DepthUtils.kt                    # Depth conversion utilities
│       │   └── PermissionManager.kt             # Permission handling helpers
│       └── res/
│           ├── layout/
│           │   └── activity_depth_visualization.xml  # Main activity layout
│           └── values/
│               └── strings.xml            # String resources & theme
```

---

## Prerequisites

### Device Requirements
- **Physical Android device** with:
  - ARCore support (Google Play Services for AR installed)
  - **Depth API support** (devices with ToF, structured light, or stereo depth cameras)
  - Android 5.0 (API 24) or higher (recommended: API 28+)

### Supported Devices (Examples)
- Google Pixel 5, 6, 7, 8, 9 series (built-in ToF)
- Samsung Galaxy S21+ with ToF
- OPPO, OnePlus, Xiaomi flagship models with ToF
- Devices with ARCore and any depth sensor supported by ARCore

**⚠️ Note:** The Android Emulator does NOT support ARCore Depth API. You must test on a physical device.

### Development Environment
- Android Studio Hedgehog (2023.1.1) or later
- Android SDK 35 (installed via SDK Manager)
- Gradle 8.1+
- Kotlin 1.9+

---

## Setup & Installation

### 1. Clone/Import Project
Open Android Studio and import this project as an existing Android Studio project.

### 2. Verify Dependencies
The project uses:
- **ARCore**: `com.google.ar:core:1.42.0`
- **AndroidX**: appcompat, constraintlayout, material
- **Kotlin**: 1.9.10

All dependencies are declared in `app/build.gradle.kts`. No manual JAR downloads needed.

### 3. Update ARCore Version (Optional)
If a newer ARCore version is available, update in `app/build.gradle.kts`:
```kotlin
implementation("com.google.ar:core:1.50.0")  // Replace with latest version
```

### 4. Build the Project
```bash
./gradlew clean build
```

### 5. Deploy to Physical Device

#### Option A: Using Android Studio
1. Connect your Android device via USB
2. Enable **Developer Mode** and **USB Debugging** on the device
3. Click **Run** (▶️) in Android Studio
4. Select your device from the dialog

#### Option B: Using Command Line
```bash
./gradlew installDebug
adb shell am start -n com.example.arcordepth/.DepthVisualizationActivity
```

---

## How to Use

1. **Launch the app** on a supported device
2. **Grant camera permission** when prompted
3. **Move your device** around the scene
   - The app requires initial motion to calibrate tracking
   - Once ARCore has enough features to track, depth estimation begins
4. **Observe the depth visualization**:
   - White areas = objects near the camera (closer depth values)
   - Black/dark areas = objects far from the camera (greater depth values)
   - Gray areas = intermediate distances
5. **Monitor the status** in the top-left corner:
   - "Depth Available: YES" = Depth data is flowing
   - "Depth Available: Waiting..." = ARCore is initializing or tracking is insufficient

### On-Screen Information
- **Status Text**: Shows depth availability and resolution
- **Legend**: "White = Near | Black = Far"

---

## Technical Details

### ARCore Depth API Integration

The app uses ARCore's **Automatic Depth Mode**, which internally:
- Fuses camera video frames
- Incorporates device motion sensors (IMU)
- Incorporates hardware depth sensors if available (ToF, structured light, stereo)
- Applies proprietary algorithms to estimate scene depth

#### Key ARCore Calls
```kotlin
// 1. Create and resume session
val session = Session(context)

// 2. Check and configure depth mode
if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
    config.depthMode = Config.DepthMode.AUTOMATIC
    session.configure(config)
}

// 3. Each frame, acquire depth image
frame.acquireDepthImage16Bits().use { depthImage ->
    // Process 16-bit depth data (in millimeters)
}
```

### Depth-to-Grayscale Conversion

The depth visualization pipeline:

1. **Acquire Depth Image**: 16-bit grayscale image from `frame.acquireDepthImage16Bits()`
   - Each pixel is a 16-bit unsigned integer (0 to 65535)
   - Values represent distance in **millimeters**

2. **Define Depth Range**:
   ```kotlin
   val NEAR_METERS = 0.3f  // 30 cm (closest meaningful depth)
   val FAR_METERS = 5.0f   // 5 m (farthest visualization distance)
   ```

3. **Normalize to [0, 1]**:
   ```kotlin
   val depthMeters = depthMm / 1000f
   val normalized = ((depthMeters - NEAR_METERS) / (FAR_METERS - NEAR_METERS))
       .coerceIn(0f, 1f)
   ```

4. **Map to Grayscale**:
   ```kotlin
   val intensity = 1f - normalized  // Invert: near = white, far = black
   val grayValue = (intensity * 255f).toInt()
   val color = Color.argb(255, grayValue, grayValue, grayValue)
   ```

5. **Render**: Draw the computed pixels to a `Bitmap` and display on `ImageView`

### How ToF Integration Works (Transparent)

When your device has a ToF (Time-of-Flight) sensor:

1. **ARCore automatically detects it** at runtime
2. **Fuses ToF depth with camera frames** to improve accuracy
3. **You don't access the ToF sensor directly** — ARCore handles it internally
4. **The Depth API abstract away the sensor type** — your code just reads the fused depth image

This abstraction ensures compatibility across different sensor types (ToF, structured light, stereo, monocular + motion).

---

## Performance Considerations

### Optimization Techniques Used

1. **Buffer Reuse**: The `depthBuffer` IntArray is allocated once and reused each frame
2. **Bitmap Reuse**: Bitmap dimensions are checked; recreation only happens if resolution changes
3. **Threading**: Depth processing runs on a separate thread to avoid blocking the UI
4. **Frame Rate**: Capped at ~60 FPS with 16ms sleep between iterations

### Tips for Better Performance

- Ensure minimum frame rate: depth processing can be computationally intensive
- On slower devices, consider downsampling the depth image (reduce width/height)
- Avoid excessive bitmap reallocations in `processDepthImage`
- Monitor memory usage in Android Profiler

---

## Troubleshooting

### "Depth Available: Waiting..."
- **Cause**: ARCore is still initializing or tracking quality is low
- **Solution**: Move the device around slowly to give ARCore time to map the environment

### "Depth Supported: OFF"
- **Cause**: Your device or ARCore version doesn't support the Depth API
- **Solution**: Update Google Play Services for AR; ensure device supports ARCore Depth
- **Reference**: Check [ARCore Depth API Support](https://developers.google.com/ar/develop/java/depth)

### App Crashes on Startup
- **Cause**: ARCore not installed or outdated
- **Solution**: Install/update Google Play Services for AR from the Play Store

### Camera Permission Denied
- **Cause**: Permission not granted or revoked
- **Solution**: 
  - Re-grant permission in Settings > Apps > ARCore Depth Visualization > Permissions > Camera
  - Uninstall and reinstall the app

### Black Screen / No Depth Visualization
- **Cause**: Depth image acquisition failed or device doesn't support Depth API
- **Solution**:
  - Ensure you're using a supported device
  - Check logcat for error messages
  - Move the device to improve tracking stability

---

## Code Examples

### Example 1: Check Depth Support
```kotlin
val session = Session(context)
val isSupported = session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
Log.i("Depth", "Depth API Supported: $isSupported")
```

### Example 2: Acquire and Process Depth
```kotlin
val frame = session.update()
try {
    frame.acquireDepthImage16Bits().use { depthImage ->
        val width = depthImage.width
        val height = depthImage.height
        // Process depth data here
    }
} catch (e: NotYetAvailableException) {
    Log.w("Depth", "Depth not yet available")
}
```

### Example 3: Depth-to-Grayscale (Utility Function)
```kotlin
val depthMm = 1500  // 1.5 meters (1500 mm)
val color = DepthUtils.depthToGrayscaleColor(depthMm)
// Result: 50% gray ARGB color (objects at 1.5m are medium gray)
```

---

## References

- [Google ARCore Depth API Documentation](https://developers.google.com/ar/develop/java/depth)
- [ARCore Java API Reference](https://developers.google.com/ar/reference/java)
- [Android Camera2 16-bit Image Handling](https://developer.android.com/reference/android/graphics/ImageFormat#RAW_DEPTH)
- [Kotlin Android Development Guide](https://developer.android.com/kotlin)

---

## License

This project is provided as-is for educational and commercial use. Feel free to modify and distribute as needed.

---

## Contributing & Support

For issues, improvements, or questions:
1. Check the troubleshooting section above
2. Review the logcat output (Run > Logcat in Android Studio)
3. Verify device compatibility with ARCore Depth API
4. Test on a different ARCore-supported device if possible

---

## Version History

- **v1.0** (2025-12-07)
  - Initial release
  - ARCore 1.42.0 integration
  - Real-time grayscale depth visualization
  - Full lifecycle and permission management

---

## Summary

This project demonstrates a complete, production-ready implementation of the ARCore Depth API on Android. It showcases:

✅ Proper ARCore session lifecycle  
✅ Runtime permission handling  
✅ 16-bit depth image acquisition  
✅ Real-time grayscale visualization  
✅ Efficient buffer reuse  
✅ Clear error handling  
✅ Device capability checking  

Use this as a foundation for your own depth-based AR applications!
