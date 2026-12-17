# VYORA Visual & UX References

All references below are used strictly as design and product-experience inspiration for VYORA (`YOUR SCREEN. YOUR UNIVERSE. • A Product by S Web Hub`). No third-party artwork, branding, or proprietary layouts are copied.

## Inspected Reference Screenshots (Local `design/references/incoming/`)

1. **`vyora_ref_liquid_glass.jpg`**
   - **Title:** Lummi — Abstract 3D Sphere
   - **Source URL:** https://lummi.ai/illustration/abstract-3d-sphere-7ywd0
   - **Observed Principles:** Deep black backdrop, high-contrast iridescent cyan/magenta rim reflections, crisp optical transmission with focused edge caustics rather than milky fog.
   - **VYORA Element Informed:** OpenGL ES 3D glass shaders (`VyoraSceneShaderRenderer`) and restrained Cyan/Violet/Pearl accent palette.

2. **`vyora_ref_widgets_viewport.jpg`**
   - **Title:** MWM — Glassify Pro Widgets and Theme
   - **Source URL:** https://mwm.ai/apps/glassify-pro-widgets-and-theme/6761159103
   - **Observed Principles:** Dark, uncluttered product showcase; compact widget card proportions; clear hairline glass borders; restrained typography hierarchy.
   - **VYORA Element Informed:** `WidgetsScreen` compact preview framing, `WidgetBitmapRenderer` specular rim, and clean category presentation.

## Browser MCP Reference Inspection Notes

- **9to5Mac — iOS 26 Liquid Glass Analysis** (`https://9to5mac.com/2025/07/02/ios-26s-new-liquid-glass-design-somehow-checks-all-the-right-boxes/`)
  - **Status:** Accessible via Browser MCP.
  - **Principles:** Optical translucency that adapts to underlying content while preserving familiarity, clear hierarchy, and restraint (avoiding visual noise).
  - **VYORA Element Informed:** Unified `VyoraTheme` / `StudioColors` token system and floating pill navigation chrome.

- **Google Play — Glass Widgets: Liquid Glass UI** (`https://play.google.com/store/apps/details?id=com.paneglow.widgets`)
  - **Status:** Accessible via Browser MCP.
  - **Principles:** Category-first widget browsing (Clocks, Weather, Battery, Calendar), readable human-friendly labels, and standalone home-screen widget configuration without third-party dependencies.
  - **VYORA Element Informed:** `WidgetsScreen` category chips, compact preview, and guided Add-to-Home flow.

- **Dribbble / Behance** (`https://dribbble.com/shots/19545081-Gazeo-Abstract-Wallpapers-App`, `https://dribbble.com/shots/26314134-Sphere-for-AI-Assistant`, `https://dribbble.com/search/liquid-glass`, `https://www.behance.net/search/projects/wallpaper%20app%20design`)
  - **Status:** Gated by anti-bot / human-verification challenge ("Let's confirm you are human"); skipped per project policy without attempting bypass.
