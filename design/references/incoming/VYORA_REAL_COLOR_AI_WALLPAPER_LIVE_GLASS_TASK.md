# VYORA — Real Color System, AI Wallpapers, Live Wallpaper/Widgets & Optical Glass

## Mission
Fix the actual Android app and verify the experience. The user reports: color options are still unavailable on the phone; wallpaper shown outside the editor differs from what appears inside/applied; wallpaper and widgets behave like static images instead of live features. Remove dead/non-working features and code-generated wallpaper presets. Do not just redesign mock screens or write a plan—investigate, explain root causes briefly, implement safely, test, and report evidence.

## Mandatory working protocol
1. Inspect current git status/diff first. Preserve all existing user changes. Never reset, clean, revert unrelated files, or overwrite work blindly.
2. Trace the full real flows: Discover/gallery → wallpaper detail → editor → preview → save/export → Android set wallpaper → home/lock screen; widget catalog → configure → add via Android launcher → provider update → interaction. Identify why each stage diverges or becomes static.
3. Distinguish features that are truly implemented from mockups, decorative previews, dead routes, placeholder data, and unsupported controls. Do not claim a feature works based only on a Compose preview or unit test.
4. Implement the highest-value coherent end-to-end changes, not scattered UI-only changes. No endless fix loops. Do not add paid APIs, subscriptions, cloud costs, or new credentials without approval. Do not expose secrets.
5. Do not use ADB, USB, wireless debugging, or access the physical phone. Build and run available source-level tests only; clearly state that phone verification was not performed.
6. Do not commit, push, publish, or deploy.

## A. Full color editor — must be visible and genuinely functional
Create an obvious Color control in the wallpaper editor, not hidden behind unrelated tabs. It must open a focused color editor for a selected target: Background, Clock, Glass Object, or Widget (only where genuinely supported).
- Full HSV/HSL color chart: hue spectrum plus a 2D saturation/brightness/value field. Do not use only a few preset swatches.
- Controls and live numeric readouts for Hue, Saturation, Brightness/Value, and Alpha/Opacity. Add hex input and RGB values; support direct editing, copy, reset, recent colors and saved custom colors.
- Alpha/transparency is real 0–100% compositing, not a blur slider. Show a checkerboard/transparency indicator and layered preview so the user can see opacity.
- Color types appropriate to target: solid, linear/radial gradient with editable stops/angle, curated palette, wallpaper-extracted palette, and glass tint. Do not show unsupported types.
- Selecting a color target must change only that target. Persist the exact values and render consistently in editor preview, saved project, exported wallpaper, live wallpaper engine, and widgets where supported.
- Ensure the controls fit mobile screens, are discoverable, accessible, responsive, and usable with touch. Add tests for state, persistence, alpha and rendering parity.

## B. Fix wallpaper preview/export/apply mismatch
Trace every renderer and code path, including built-in, uploaded, generated, preview, export, and live WallpaperService paths. Establish one canonical wallpaper composition/render pipeline and shared model/configuration.
- The same source asset, crop/scale, color treatment, overlays, clock, motion layers, glass objects, and user settings must produce consistent output everywhere. Differences should only be due to documented platform constraints (e.g. lock vs home screen).
- Remove legacy renderer branches that silently add baked glass tiles or alter the composition. No forced glass circle/tile. Default wallpaper should be clean unless the user adds a glass object.
- Fix state serialization/restoration, aspect ratio, density, crop, color-space/alpha, and stale cache issues causing the editor and applied wallpaper to differ.
- Add deterministic tests that compare preview/export render configuration and assert no hidden glass decoration is injected.

## C. Wallpapers must be AI-generated images, not code-drawn wallpaper art
- Stop creating wallpaper artwork procedurally with Canvas, gradients, shaders, vector primitives, or Kotlin drawing code. Do not present algorithmic gradients/geometric shapes as finished wallpapers.
- Use an actual image-generation model/service to generate original high-quality wallpaper image assets. First inspect existing integrations, credentials/configuration and installed Antigravity image-generation skills/tools. Reuse an available image generator where possible.
- Do not invent a working API, fake generated outputs, hardcode demo URLs, or silently introduce a paid provider. If a provider requires a key, billing, or approval, implement a clear provider interface and setup/status UI, and report the blocker rather than pretending generation works.
- Generated wallpaper is a real image asset stored through the app's existing supported asset pipeline with metadata, thumbnails, dimensions, provenance/model info where available, and durable local access. Handle loading, failure, retry, offline access and deletion.
- Remove all existing code-generated wallpaper artwork/presets that are broken, nonfunctional, misleading, or low-quality. Keep only verified image assets and functional user-uploaded/generated items. Do not delete user-created files/projects. Migrate or hide legacy entries safely; do not silently destroy data.
- Add an actual generation flow with prompt, aspect ratio/device target, style controls, variation/regenerate, save to My Studio, and clear generation status. The output must be a real generated image, not a placeholder.

## D. Make wallpapers genuinely customizable and animated
Treat the generated image as the visual base layer, not the entire feature. Build an editable composition around it:
- Layer-based editor for supported elements: image base, clock, date, weather (only if data source exists), user-added glass objects, and widgets/shortcuts only where Android platform permits.
- Per-layer visibility, position, scale, rotation, opacity, color, typography, z-order and reset. Keep controls scoped to selected layer.
- Motion editor with genuinely supported animation parameters: parallax/gyro (with sensor availability and battery-aware fallback), subtle drift, particle/ambient motion only if implemented as overlays, speed/intensity, direction, and reduced-motion/off switch. Avoid fake motion sliders.
- Persist composition and motion config and ensure the WallpaperService actually reads and animates it continuously. Handle lifecycle, surface recreation, visibility, pause/resume, low-power mode, sensor cleanup and battery use.
- Clearly distinguish a static exported image from a live wallpaper. Never label a static bitmap as live/animated.

## E. Widgets must be real Android widgets, not screenshots
Audit every catalog type against its AppWidgetProvider, manifest registration, RemoteViews layout, configuration activity, data source, update scheduling, and tap actions.
- Remove/hide widget types that are only decorative previews or routed to a generic clock provider without their own correct implementation.
- For each retained widget, implement an actual Android home-screen AppWidgetProvider with correct manifest metadata, per-instance configuration/state, responsive RemoteViews layouts, real data, scheduled/event-driven updates within Android limits, and meaningful PendingIntent interactions.
- Clock widgets must show actual current time and update correctly; countdowns must persist a target and refresh; notes must save/edit actual user content; world clock must use selected IANA time zones and update. Other widgets must use real data sources or be removed until supported.
- Respect Android background execution and update-frequency limits. Do not promise second-by-second widget updates if Android restricts it; use exact alarms only when justified/allowed and explain limitations. Use user-visible refresh/open-app actions as appropriate.
- Add per-widget color/transparency/size controls only where RemoteViews can render them. Ensure widget appearance reflects saved configuration rather than a static sample.
- Verify providers and metadata compile and add tests for provider routing/config persistence. State clearly if launcher-level verification is unavailable.

## F. True 3D optical glass — not CSS/blur circles
Replace flat blurred circles and translucent CSS-like shapes with physically convincing glass objects. This must be real rendering, not just a label or decorative blur.
- Use actual 3D geometry or a physically motivated renderer with thickness, curved surfaces/bevels, refraction, Fresnel reflections, environment reflections/highlights, internal depth, chromatic dispersion kept subtle, and realistic light transmission.
- Add light scattering/caustics where feasible: visible refracted background distortion, edge concentration, soft focused light patterns, and internal highlights. Glass should visibly bend the wallpaper behind it, not simply blur it.
- Offer multiple genuinely distinct forms (sphere, lens, rounded glass slab, droplet, ring/torus, prism) only if renderer supports each correctly. User can add/remove/resize/rotate/reposition; no mandatory circle and no hidden default object.
- Provide material controls: IOR/refraction strength, thickness, roughness, tint, opacity/transmission, edge highlight, dispersion and lighting. Use sensible ranges and presets; don't expose fake parameters.
- Performance fallback for devices without required GPU features: clearly named simplified material mode, not pretend it is full optical glass. Keep frame rate and thermal/battery use under control.
- Ensure glass is rendered consistently in preview, live wallpaper and export. If full scattering/caustics cannot be supported by current renderer/device, document the limitation and implement the best physically credible supported subset—do not call a blur circle “3D glass”.

## G. Remove unused features and simplify
- Inventory navigation, screens, buttons, tabs, models, services, widget types, wallpaper presets and settings. Identify unused, duplicate, placeholder and broken items with code evidence.
- Remove dead UI/actions and nonfunctional catalog entries. Keep user projects and data safe. Do not remove useful infrastructure merely because it is not currently visible.
- Simplify the user journey: choose wallpaper → customize selected layer/color/motion → preview → save → set as live wallpaper; choose widget → configure → add to home screen.
- Avoid mixing every customization into one crowded panel. Use focused selection and contextual controls. Clearly label unsupported features as unavailable or remove them.

## Acceptance gates — report each as PASS / FAIL / NOT VERIFIED
1. Color editor is discoverable on Android UI and full HSV/alpha controls update the actual composition.
2. Alpha/transparency is preserved through save, preview, export and rendering.
3. Same wallpaper composition is used in editor, export and apply/live paths; no forced glass circle.
4. Wallpaper artwork comes from a real image-generation provider or user upload; no code-drawn wallpaper art remains in active catalog.
5. Generated image can be customized with persistent layers and working motion in WallpaperService.
6. Every retained widget has a real provider, data, update behavior and tap/config actions; fake types removed.
7. Glass uses supported 3D/refraction/scattering rendering, not just blur.
8. Unused/broken features removed safely; user projects preserved.
9. Run relevant unit/UI tests, lint and assembleDebug. Fix only verified regressions; no speculative fix loops.
10. Provide changed files, test/build results, APK path only if newly built and verified, and an honest list of device/launcher checks not performed.

## Required response before implementation
First send a concise investigation summary: exact root cause for missing color controls, preview/apply mismatch, static wallpaper/widget behavior, and which glass renderer is actually used. Then proceed to implementation in this same task. Do not stop at a design document or mockup.
