# Video Editor & Saver

A native Android application built with Kotlin and Jetpack Compose that allows users to import, preview, edit, and save public Instagram videos safely.

## Features

- **Clean Architecture**: Built with Kotlin and Jetpack Compose for a modern, scalable codebase
- **Home Screen**: Welcome message and "Import Public Video" button
- **Import Screen**: Paste public Instagram video URLs with validation and metadata fetching
- **Video Preview**: Preview videos with playback controls (coming soon)
- **Video Editing**: Trim videos and adjust brightness/contrast (coming soon)
- **Safe Export**: Save edited videos to device storage using MediaStore API (coming soon)

## Tech Stack

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose (Material3)
- **Video Playback**: ExoPlayer (Media3)
- **Video Processing**: MediaExtractor, MediaMuxer (or FFmpeg)
- **Storage**: MediaStore API
- **Networking**: OkHttp
- **Architecture**: Clean Architecture with MVVM pattern

## Requirements

- Android Studio Hedgehog (2023.1.1) or later
- JDK 17 or later
- Android SDK 24+ (Android 7.0+)
- Gradle 8.5+

## Setup Instructions

1. **Clone or download this repository**

2. **Open in Android Studio**
   - Launch Android Studio
   - Select "Open" and navigate to the `android-app` folder
   - Wait for Gradle sync to complete

3. **Configure SDK**
   - Ensure Android SDK 34 is installed
   - Set up an Android Virtual Device (AVD) or connect a physical device

4. **Build and Run**
   - Click the "Run" button (green play icon) or press `Shift+F10`
   - Select your target device
   - The app will build and launch automatically

## Building Release APK

To build a release APK for Play Store:

1. **Generate a signing key** (if you don't have one):
   ```bash
   keytool -genkey -v -keystore video-editor-saver.jks -keyalg RSA -keysize 2048 -validity 10000 -alias video-editor-saver
   ```

2. **Configure signing in `app/build.gradle.kts`**:
   ```kotlin
   android {
       signingConfigs {
           create("release") {
               storeFile = file("path/to/video-editor-saver.jks")
               storePassword = "your-store-password"
               keyAlias = "video-editor-saver"
               keyPassword = "your-key-password"
           }
       }
       buildTypes {
           release {
               signingConfig = signingConfigs.getByName("release")
               isMinifyEnabled = true
               proguardFiles(
                   getDefaultProguardFile("proguard-android-optimize.txt"),
                   "proguard-rules.pro"
               )
           }
       }
   }
   ```

3. **Build release APK**:
   - In Android Studio: Build → Generate Signed Bundle / APK
   - Or via command line: `./gradlew assembleRelease`

## Project Structure

```
android-app/
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── java/com/example/videoeditorsaver/
│   │       │   ├── MainActivity.kt          # Main entry point
│   │       │   ├── data/                    # Data layer
│   │       │   │   └── VideoMetadataRepository.kt
│   │       │   ├── model/                   # Data models
│   │       │   │   └── VideoMetadata.kt
│   │       │   └── ui/                      # UI layer
│   │       │       ├── screens/
│   │       │       │   ├── HomeScreen.kt
│   │       │       │   └── ImportLinkScreen.kt
│   │       │       └── theme/
│   │       │           ├── Theme.kt
│   │       │           └── Type.kt
│   │       ├── res/                         # Resources
│   │       └── AndroidManifest.xml
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## Permissions

The app requests the following permissions:
- `INTERNET`: To fetch video metadata and download videos
- `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE`: For Android 12 and below
- `READ_MEDIA_VIDEO`: For Android 13+ to access video files

All permissions are requested at runtime and handled gracefully.

## Disclaimer

This app is **not affiliated with Instagram or Meta**. It supports only publicly accessible video content and is designed as a video editor and saver tool, not a raw downloader. Users are responsible for ensuring they have the right to download and edit any content they use with this app.

## Development Status

### ✅ Completed
- Project structure and setup
- Home screen with welcome message
- Import screen with URL validation
- Basic metadata fetching (placeholder)
- Navigation between screens
- Material3 theming

### 🚧 In Progress
- Video preview with ExoPlayer
- Video trimming functionality
- Brightness/contrast adjustments
- Video export to device storage
- Progress indicators during export
- Success/error handling

### 📋 Planned
- Share functionality
- Edit another video flow
- Thumbnail preview
- Real metadata extraction from Instagram

## Contributing

This is a private project. For issues or suggestions, please contact the maintainer.

## License

Copyright (c) 2024 Video Editor & Saver. All rights reserved.



