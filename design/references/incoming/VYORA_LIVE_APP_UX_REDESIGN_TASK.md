# VYORA — Live Android App UX Audit, Redesign & Functional Repair

## Assignment
Continue the EXISTING VYORA project and conversation. Inspect how the app currently behaves and looks, identify real defects, then implement and verify the highest-impact UX, UI, navigation, permission and functional repairs. Do not return only a plan or mockup. The user authorizes implementation in this existing workspace.

## Critical user restriction
**DO NOT USE THE USER'S PHONE. DO NOT USE ADB, USB, wireless debugging, scrcpy, Android device mirroring, or phone screenshots.** The user explicitly instructed that this task must not use their phone. Do all investigation from source code, existing project artifacts, build/test tooling, and (only if lightweight and already configured) an emulator. Do not attempt to connect or reconnect any physical device. In the final report, disclose that physical-device behavior was not verified because the user prohibited phone access.

## Existing destination
Antigravity conversation: https://antigravity.google.com/r/075d4860-9800-4c18-9eaf-35fd02274b64-v2?p=c%2F8d022033-9e0a-4c1f-af3a-27639133f22a%3Fproject%3Doutside-of-project
Existing project directory: C:\Users\RYZEN\.gemini\antigravity\scratch\wallpaper-widget-studio
Android package: com.prismstudio.personalization
Latest known state (verify before changes): branch master, commit 761ba03. This may have changed; inspect actual Git state first.

## 1. Start with the existing app and evidence
1. Confirm the open workspace/project path. Do not create a replacement application or new project.
2. Inspect `git status --short --branch`, latest commit, uncommitted changes, module structure and Gradle configuration. Preserve user changes.
3. Inspect the actual Compose navigation, app theme/tokens, screen implementations, state, persistence, WallpaperService/engine, shader/rendering code, sensors, depth/photo flow, widget providers, RemoteViews/Glance output and widget instance configuration.
4. Reconstruct actual screen behavior from source and any existing screenshots, recordings or test artifacts. Do not use a phone/device.
5. Classify each important feature as PASS, PARTIAL, BROKEN or NOT IMPLEMENTED, with source/test evidence.
6. Identify root causes before editing. Do not infer functional support from a screen label, a provider class, or a preview.

## 2. Browser MCP and visual reference research
Browser MCP is already configured in Antigravity. Existing config: C:\Users\RYZEN\.gemini\antigravity\mcp_config.json. Server name: browsermcp. Installed package: @browsermcp/mcp 2.4.0. Do not create a duplicate server or overwrite other MCP entries.
Use the connected Browser MCP `browser` tool to inspect the references below, capture useful screenshots, and store them in `design/references/` in the project. Add a README with title, source URL, observed design principles, and the VYORA element it informs. If a site blocks access, record that honestly and move on. Do not solve CAPTCHAs or copy site assets.

Reference sources:
- Wallpaper gallery: https://dribbble.com/shots/19545081-Gazeo-Abstract-Wallpapers-App
- Wallpaper app inspiration search: https://www.behance.net/search/projects/wallpaper%20app%20design
- Abstract 3D glass sphere: https://lummi.ai/illustration/abstract-3d-sphere-7ywd0
- 3D sphere / assistant art direction: https://dribbble.com/shots/26314134-Sphere-for-AI-Assistant
- Liquid Glass visual exploration: https://dribbble.com/search/liquid-glass
- Liquid Glass analysis: https://9to5mac.com/2025/07/02/ios-26s-new-liquid-glass-design-somehow-checks-all-the-right-boxes/
- Widget inspiration: https://play.google.com/store/apps/details?id=com.paneglow.widgets
- Glassify widgets: https://mwm.ai/apps/glassify-pro-widgets-and-theme/6761159103

The following reference screenshots were captured from the browser and are attached to this Antigravity task:
- vyora_ref_liquid_glass.jpg — Lummi abstract 3D sphere page; material, refraction, glass-object inspiration.
- vyora_ref_widgets_viewport.jpg — MWM Glassify widget product page; widget visual presentation inspiration.
Treat reference images as inspiration only, not templates. Do not copy branding, layouts, artwork or proprietary assets. Create original VYORA design and artwork.

## 3. Product identity and target experience
Brand: VYORA
Attribution: A Product by S Web Hub
Tagline: YOUR SCREEN. YOUR UNIVERSE.
Visual identity: premium futuristic Liquid Glass; deep black/graphite, pearl/silver, restrained cyan/violet accents; optical transparency, refraction, edge highlights, controlled blur, subtle reflections and iridescence.
Product journey: Discover → Tap → Customize → Preview → Apply → Enjoy.
The app must feel intuitive and delightful to a nontechnical user. Hide implementation details under optional Advanced settings. Do not turn the UI into an engineering dashboard.

## 4. Actual observed issues to reproduce and repair

### Discover
- Brand/tagline content appeared clipped at the top.
- A large permissions card asked for Photos/Media, Notifications and Approximate Location together, before the user started the related features.
- Engineering copy appeared in the UI, including "Real-time Haze backdrop sampling paired with calibrated charles-liquid-glass rim physics."
- The AMOLED selector wrapped/clipped its label.
- Vertical spacing and large empty areas weakened information hierarchy; technical Platform Modules information was prominent and clipped behind bottom navigation.
Target: an editorial discovery home with a strong featured wallpaper/collection, curated sections, categories, widget discovery, and clear next actions. Request permissions contextually only when needed and explain benefits in plain language.

### Wallpapers
- The two-column wallpaper grid and current artwork were a strength; preserve them.
- Heading, My Photo, Go Live and Customize controls were oversized.
- Bright yellow primary actions conflicted with intended identity.
- Active wallpaper card consumed too much screen area; lower cards were partly hidden near bottom navigation.
Target: efficient beautiful gallery, readable filters/categories, favourites, wallpaper detail/preview, simple customization route, and actual Android apply flow. Do not remove Go Live or My Photo functionality.

### Widgets
- Technical subtitle "True-output preview rendered by the exact home-screen bitmap engine" appeared in the UI.
- A large preview consumed much of the page; category choices and appearance controls were pushed down.
- All-caps category chips/buttons were oversized and visually heavy.
Target: visual widget discovery, understandable categories, widget style selection, simple editor, truthful preview, configuration/save and guided add-to-home-screen flow. Distinguish app preview from real launcher output.

### Create
- Main copy exposed "X/Y/Z" and "OpenGL ES shader" implementation terminology.
- Large technical preset buttons dominated the page; lower options were clipped near bottom navigation.
Target: guided creative playground with scene templates, tap-to-select visible objects, easy add/remove shapes, style/material/color/motion controls, immediate preview, save/duplicate/reset. Put axis mapping, sensitivity, calibration and advanced motion behavior behind an optional Advanced panel.

### My Studio
- It mainly displayed Appearance Mode and device diagnostics (API, RAM, GLES, gyro, AGSL RuntimeShader, RenderEffect Blur, quality).
- Large unused black space dominated the rest of the page.
Target: personal library for saved wallpapers, widgets, creations, themes/setups, favourites, recents, continue editing, duplicate, rename, delete and restore. Move device compatibility/renderer diagnostics under Settings → Advanced → Device compatibility. Keep appearance mode accessible but not the page's primary purpose.

## 5. One consistent VYORA design system
Create/reuse semantic design tokens for:
- backgrounds and layered surfaces;
- primary, secondary and tertiary text;
- accent colors, selected states and focus states;
- typography scale and weights;
- spacing, radii, borders, glass treatments, shadows and elevation;
- icon sizes, button heights and hit targets;
- navigation and system insets;
- motion duration/easing and reduced-motion behavior.

Replace arbitrary yellow-filled CTAs and inconsistent purple selections with a cohesive restrained cyan/violet/pearl system. Avoid a generic purple gradient UI. Glass should feel deliberate and optical—not a low-contrast milky blur on everything. Maintain text contrast and legibility. Use premium typography and compact, consistent controls. Ensure content never clips at screen edges or becomes inaccessible behind fixed bottom navigation. Provide consistent dark, AMOLED and light modes with genuine contrast. Respect accessibility and touch target guidance. Motion must clarify interaction, not slow down the app.

## 6. Functional audit and fixes — no fake feature behavior

### Wallpapers
Audit browse, search/filter, details, favourite/save, gallery/photo picker, presets, customize, save/duplicate/reset, static wallpaper selection (Home/Lock/Both), true live wallpaper preview and system apply flow. Inspect the existing WallpaperService lifecycle and renderer, visibility pause/resume, GL resource cleanup, sensor registration, thermal/battery cost, and error handling. Only claim behavior that is supported in source and tests.

### Depth and motion
Verify depth segmentation truly creates usable foreground/background layers. Do not call a zoom or simple parallax a depth effect. Verify object creation/removal, per-object settings, axis mapping, orientation, calibration, sensitivity, smoothing, damping and sensor lifecycle where implemented. Provide graceful fallback when a sensor or capability is absent. Do not make up capability detection.

### Widgets
Inspect every provider and actual RemoteViews/Glance output. Test digital clock, analog clock, battery, calendar, weather and any other advertised categories separately. Verify each provider's actual layout, data, configuration, per-appWidgetId state/persistence, resize behavior, update scheduling, edit/remove, and launcher installation semantics. A provider class or in-app bitmap preview is not proof of a functional home-screen widget. Do not fake data or claim exact launcher output without actual evidence. Avoid aggressive polling and respect Android widget update/battery constraints. Where incomplete, implement only if safely in scope; otherwise represent as unavailable/coming soon honestly.

### Permissions
Audit necessity and timing. Prefer Android Photo Picker/scoped picker over unnecessary broad media permissions. Request notification permission only when the user enables notification functionality. Request approximate location only when activating location-based weather. Explain the reason in context and handle denial gracefully. Avoid blocking the whole app behind an upfront multi-permission card.

### Navigation and state
Check back stack, bottom-navigation scroll/selection state, deep links/routes, empty/loading/error states, save/restore, process recreation and persistence. Ensure state is not lost during visual refactoring. Ensure controls have real callbacks and do not look enabled if they do nothing.

## 7. Engineering and scope constraints
- Preserve Kotlin + Jetpack Compose and existing sound native architecture.
- Preserve existing WallpaperService, OpenGL renderer, shader engine and bitmap widget renderer where sound; refactor only with evidence.
- Respect Android API availability gates for RuntimeShader/RenderEffect and provide fallbacks.
- Home widgets have RemoteViews/Glance limitations; do not promise arbitrary continuous Compose/GPU shader or gyro behavior on launcher widgets.
- Preserve local-first storage and user-created content. No destructive resets or migration/data-loss risk.
- Do not add cloud backend, paid API, analytics, subscriptions, external services, launcher product, website or owner dashboard in this task.
- Do not add new dependencies unless a real verified need exists and the benefit outweighs cost; explain before adding.
- Keep performance usable on lower-end Android devices: avoid stacked expensive blur, unnecessary recomposition, oversized bitmaps, repeated decoding, persistent rendering while invisible and frequent polling.
- Do not upgrade Gradle/AGP/SDK unless a verified build/compatibility issue demands it. Explain any required upgrade.
- No commits, pushes, releases or deployment.

## 8. Implementation process (execute, do not stop at a plan)
1. UNDERSTAND: inspect current repository, source, project state, screenshots/artifacts and current functionality.
2. INVESTIGATE: reproduce issues from source/tests, classify PASS/PARTIAL/BROKEN/NOT IMPLEMENTED and identify root causes.
3. DESIGN: establish tokens/components and concise screen-by-screen structure before implementing.
4. IMPLEMENT: repair the five main tabs and the most important actual functionality/permission/navigation defects, preserving existing capabilities. Make coherent changes, not cosmetic one-offs.
5. TEST: run relevant unit tests, lint/static checks and build. Add targeted tests for changed state/logic and widget renderer behavior. Use only available lightweight emulator/test capability if it is already configured; do not access physical phone or ADB.
6. REVIEW: inspect Git diff/status, verify no unrelated changes, inspect screenshots/previews if available.
7. REPORT: evidence-based results.

Avoid fix loops: reproduce → inspect root cause → smallest sound fix → verify. After two focused unsuccessful attempts on the same defect, stop and report the blocker instead of stacking speculative patches. Preserve uncommitted user work.

## 9. Acceptance criteria
- All five primary tabs have a consistent polished VYORA identity.
- No important controls/text/cards/presets clip or get hidden behind bottom navigation.
- Discover communicates useful things to explore and do next.
- Wallpaper browsing, detail, customization and apply are understandable and wired to real behavior.
- Widget discovery, editing, persistence and real launcher support are correctly represented; no false feature claims.
- Create feels like an approachable visual playground, not an engineering console.
- My Studio is a useful personal library; diagnostics move to advanced settings.
- Permissions are contextual and minimal.
- Existing depth/motion/wallpaper/widget capability is preserved or accurately described as incomplete.
- No mock functionality, fake depth, dummy "live" output or misleading preview claims.
- App builds and tests pass as reported; limitations are explicit.

## 10. Required final report
Provide:
1. Baseline audit and feature status table (PASS/PARTIAL/BROKEN/NOT IMPLEMENTED).
2. Reference screenshots/links reviewed and how each informed the original VYORA system.
3. Before/after screenshots or previews from source/test/emulator where available; do not manufacture device screenshots.
4. Design system and screen-level changes.
5. Important changed files and rationale.
6. Tests/lint/build commands and exact results.
7. Git diff/status and confirmation that no commits/pushes/deployments were made.
8. Explicitly state: no phone/ADB/USB access was used, so physical device verification remains outstanding.
9. Known limitations and next milestone.

Do not say "all fixed" unless every accepted flow has evidence. Be factual, preserve the existing project and leave it reviewable.