# VYORA — Android Personalization Platform

**A Product by S Web Hub** · *Your Screen. Your Universe.*

VYORA is a Kotlin + Jetpack Compose Android personalization studio combining AI-generated wallpapers, an OpenGL ES 2.0 3D Liquid Glass live wallpaper engine, a Clock & Time design gallery, a full HSV + Alpha color studio, and real Android home-screen AppWidgets.

## Core Features

- **AI-Generated Wallpaper Gallery (`feature:wallpapers`)**
  - Curated 9:16 AI-generated wallpaper assets (`app/src/main/assets/wallpapers/`) plus user photo import (`PickVisualMedia`).
  - Clean default rendering — zero forced glass circles or baked overlays.
  - Guided wallpaper customizer with focused sections: **Clock & Time**, **Color**, **Glass Objects**, **Motion**, and **Background**.
- **Full Color Studio (`core:designsystem/VyoraColorPicker.kt`)**
  - 2D Saturation × Brightness chart, 0–360° Hue bar, 0–100% Alpha/Opacity bar with checkerboard transparency indicator, direct HEX (`#AARRGGBB`) input, live RGB/HSV readouts, Reset, Recent & Saved custom swatches.
  - Target-scoped editing for Wallpaper Clock, Glass Objects, Glow, Backdrop, and Widget Text/Accent/Surface.
- **3D Optical Liquid Glass & Live Wallpaper Engine (`engine:wallpaper`, `app/.../wallpaper`)**
  - OpenGL ES 2.0 SDF renderer (`VyoraSceneShaderRenderer`) with Snell-like RGB chromatic refraction, Fresnel rim, internal caustics, and rotation-vector tilt/touch parallax (`RotationVectorMotionController`).
  - Matching per-pixel optical refraction for static wallpaper export (`LiquidGlassWallpaperEngine.renderCompositionBitmap`).
  - Genuine Android `WallpaperService` (`VyoraLiveWallpaperService`) that reads persisted `LiveCompositionConfig` from Room, pauses when invisible, and throttles under Battery Saver.
- **Clock & Time Design Gallery (`core:model/ClockDesignCatalog.kt`, `engine:wallpaper/ClockFaceCanvasRenderer.kt`)**
  - 12 rendered clock faces (8 Digital including Editorial Bold, Minimal Thin, Serif, Stacked, Dot Matrix, Outline, Liquid Glass, Gradient; 4 Analog including Classic, Minimal Hands, Orbital Ring, Glass Dial).
- **Real Android Home-Screen Widgets (`engine:widget`, `feature:widgets`, `app/.../widget`)**
  - 8 real `AppWidgetProvider`s registered in `AndroidManifest.xml` with per-`appWidgetId` Room persistence (`WidgetConfigureActivity`):
    - Digital Clock, Analog Clock, Battery, Calendar, Weather (Open-Meteo), World Clock, Event Countdown, Quick Notes.
  - 22 visual presets (`WidgetPresetCatalog`) with live preview parity.
- **Depth Photo Studio & 3D Motion Studio (`feature:creator`, `engine:depth`)**
  - On-device ML Kit Subject Segmentation for foreground/background depth parallax and interactive 3D glass scene composition.

## Architecture

Multi-module Gradle project (Kotlin, Jetpack Compose, Room, DataStore, OpenGL ES 2.0, Coroutines, Kotlinx Serialization):

- `app` — Navigation shell (`Discover`, `Wallpapers`, `Widgets`, `Create`, `My Studio`), `WallpaperService`, `AppWidgetProvider`s
- `core:model`, `core:common`, `core:data`, `core:database`, `core:network`, `core:designsystem`
- `engine:wallpaper`, `engine:widget`, `engine:depth`
- `feature:discover`, `feature:wallpapers`, `feature:widgets`, `feature:creator`, `feature:studio`

## Build & Test

```bash
./gradlew :core:model:test testDebugUnitTest :app:lintDebug assembleDebug
```
