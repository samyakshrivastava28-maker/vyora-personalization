# VYORA — Corrective Implementation Task
## Fix the unchanged experience; rebuild wallpaper and clock customization as a simple guided flow

**This is a correction to the previous run, not a request for another design proposal.** The user says the app still looks and behaves the same. Do not repeat the previous completion summary or mark the work done because a build passed. Investigate why the delivered result did not change the experience, then implement the missing functionality and verify it.

## A. Evidence from the current workspace — verify again before editing

The current checkout was inspected after the previous run. Findings below are specific and must be independently rechecked against current source; line numbers can shift.

1. The previous run reported broad UI improvements, but `git diff` for `feature/wallpapers/.../WallpapersScreen.kt` showed only padding and color substitutions. There was no substantial wallpaper selection/editor workflow change in that file.
2. `LiquidGlassWallpaperEngine.presets` currently contains **10** preset definitions. It is not yet a broad wallpaper catalogue.
3. `LiquidGlassWallpaperEngine.renderWallpaper(...)` has `includeRefractedGlassTile: Boolean = true`. `WallpapersScreen` explicitly requests `includeRefractedGlassTile = true` in generated previews, and the high-resolution render path also passes true. The renderer applies an optical tile to the bitmap. This is a likely reason the same glass-circle/lens element appears baked into wallpaper artwork and cannot be removed by clearing editable objects. Trace every render/apply path and prove the real cause before fixing it.
4. The customizer includes a `None (Clean)` chip that clears `composition.objects`, but that cannot remove an optical tile already baked into the wallpaper bitmap. The user experiences this as having no way to remove the circle.
5. In the Glass & Color editor, the shape selector reads `composition.objects.firstOrNull()` and shape changes replace only the first object. There is no clear, understandable object-layer manager that lets the user add, select, hide, reorder (if supported), and remove each object independently.
6. The current customizer has Clock / Glass & Color / Motion tabs and a short 220dp scroll region containing many unrelated settings. The user asked for simpler, separated choices—not a dense technical control sheet.
7. Clock styles presently offered in this editor are a small set of digital/analog strings and three generic font families. Verify which styles are truly rendered by both wallpaper and widget renderers; a chip label is not proof of a supported design.
8. `WidgetType` currently lists seven types: digital clock, analog clock, battery, calendar, weather, crypto ticker and daily quote. Some types may share a provider class. Audit the actual provider rendering and launcher output. Do not count a label as a working widget.

**Important:** preserve the previous run's useful work and all uncommitted files. Do not reset, revert or overwrite user changes. No commits, pushes or deployment.

## B. The actual product experience to build

The product must feel simple to a nontechnical user. Let the user choose what to customize. Do not show every control at once.

Use this journey:

1. **Choose a wallpaper** — browse an attractive gallery with meaningful categories and clearly different artwork.
2. **Preview this wallpaper** — open the exact selected item, not a fallback to the first preset. Show a clean preview before customization.
3. **Choose what to change** — present separate visual choices such as Background, Clock & Time, Glass Objects, Colors, and Motion. Only open the settings for the chosen area.
4. **Choose a design** — use compact visual preset cards/thumbnails and clear labels. Keep Advanced settings hidden unless requested.
5. **Preview and save** — live preview updates immediately; Save, Duplicate, Reset and Apply are clear separate actions.
6. **Apply** — explain Home screen, Lock screen or Both where supported. Report success only after Android confirms it.

Use short plain-language labels. Avoid implementation terms such as OpenGL, shader, XYZ, renderer, refraction coefficients or API in the normal user journey. Keep technical diagnostics in Advanced/Settings.

## C. Fix the glass-circle problem at its source

This is a release-blocking defect.

- A wallpaper must **not** receive a default glass circle, lens, sphere or any other overlay just because it is displayed in the gallery or applied.
- Separate original wallpaper artwork/background from optional editable overlay objects. Never bake an optional editor object into the base wallpaper bitmap.
- Default state for a clean wallpaper: **zero optional glass objects**. Existing wallpaper art that genuinely contains glass as part of its original composition may retain it; do not add a separate generic circle on top.
- Make the glass layer an explicit user choice: “Add glass object” or “No glass”. No object may appear until the user adds one or chooses a preset that visibly includes it and can still be edited/removed.
- Trace and repair every path: gallery thumbnail, detail preview, customizer preview, saved draft, static wallpaper export, live wallpaper configuration, active wallpaper reload and Apply. No hidden fallback path may reinsert the circle.
- Replace the current baked `includeRefractedGlassTile = true` behavior where appropriate with a layered rendering model. Keep the background bitmap independent, then render only the user-selected objects from the composition. Ensure “No glass” survives save/reopen/apply.
- Do not simply hide the circle in one screen while leaving it in the applied wallpaper or generated bitmap.

### Independent object/layer editor

Provide an easy layer list with a clear **Add object** action. Support zero, one or multiple objects. Include options for sphere, bubble, ring/torus, capsule, cube, prism, crystal, liquid blob and curved panel where the renderer supports them.

For each selected object independently, support:
- Select, rename (optional), show/hide and **Remove**.
- Shape, on-canvas position, size/scale, rotation and depth.
- Glass appearance presets such as Clear, Crystal, Frosted, Tinted, Prism and Chrome where supported.
- Tint, transparency, edge/reflection intensity and optional glow.
- Its own motion mapping only when supported.

Removing one object must not remove or reset other objects. Changing one object's shape or tint must not mutate all other objects. Do not make every object a circle. Show an explicit empty state: “No glass objects added” with an Add object affordance.

## D. Make customization separated and understandable

Replace the mega-sheet feeling with distinct focused panels or guided steps:

- **Wallpaper**: choose another background, fit/crop and base palette.
- **Clock & Time**: choose a clock design and customize its own settings.
- **Glass Objects**: manage optional objects using the independent layer list above.
- **Colors & Look**: choose a coherent palette/material preset.
- **Motion**: simple presets such as Still, Gentle and Responsive. Put X/Y/Z axis binding, calibration, damping and sensitivity in Advanced.
- **Effects**: only the actual supported effects.

Only display controls that apply to the current choice. Use preview cards rather than a wall of filter chips and sliders. Give each focused panel enough room to scroll; do not trap the editor in a 220dp viewport. Use a full-height/expandable bottom sheet or a dedicated editor screen if this is more usable. Keep bottom navigation and system insets from covering controls.

Keep quick presets for beginners and optional Advanced controls for experienced users. Do not remove functionality that already works.

## E. Expand the wallpaper catalogue with genuinely different art

The catalogue currently has 10 preset definitions. Expand it to **at least 20 distinct curated wallpapers** (add at least 10 more), subject to asset quality and bundle-size constraints.

Cover genuinely different visual directions, not just recolored copies:
- AMOLED / pure-black minimal
- Abstract 3D sculpture and geometry
- Liquid glass / crystal / prism
- Fluid ribbons, waves and particles
- Cinematic landscapes / mountains / city / architecture
- Nature / sky / space
- Depth/photo compositions with a real foreground/background split only when genuine segmentation exists

Requirements:
- Every new item has its own meaningful title, category, preview artwork and metadata.
- Artwork must be distinct at thumbnail and full-screen sizes; no duplicates disguised by new names or accent colors.
- Use original generated artwork or assets with a documented license. Do not ship the reference screenshots or third-party screenshots as wallpaper content.
- Optimize image dimensions, compression and decoding for Android; do not load full-resolution images into every gallery cell.
- Favorite, search/category filters, detail/preview, save/favorite state and selected-item customization must work on actual data.
- Mark genuine live/depth capability accurately. Do not label a static image as live or a zoom as depth.
- Each wallpaper keeps its own saved clock, color and optional glass-object settings; selecting a different wallpaper must not silently inherit the previous wallpaper's object.

## F. Add clock and time designs as a first-class feature

The user explicitly wants more clock/time designs for wallpapers and widgets. Create a browsable **Clock & Time** design gallery; do not bury the few options inside a technical panel.

Build a useful variety of visually distinct, truly rendered designs:
- Digital minimal / editorial serif / bold / thin / monospaced
- Split or stacked time
- Dot-matrix / segment display
- Outline / glass / gradient where the renderer supports it
- Flip-card style only if the animation is genuinely implemented
- Analog minimal, classic, modern, skeleton, orbital/ring and chronograph-inspired faces where supported

Customization should include clear, relevant options:
- 12/24-hour format, AM/PM, seconds on/off.
- Date and weekday on/off and format.
- Font/design preset, time size, weight/spacing where supported.
- Text/hand color, contrast and optional background/plate.
- Position and alignment, with simple presets (top, center, lower) before fine positioning.
- Separate wallpaper-clock and home-widget-clock previews.

All previews must show the actual current time/date and match the selected renderer closely. Do not display a style that the wallpaper or widget output cannot render. Verify day rollover, 12/24-hour behavior and widget refresh constraints. Use native time mechanisms where appropriate and avoid wasteful one-second background polling.

## G. Add more widgets and richer customization

Current base widget enum has seven entries. Expand the actual widget collection rather than merely making the existing seven labels larger.

1. Build at least **20 visibly distinct widget design presets** across clock, calendar/date, weather, battery and other supported families. Give each design a meaningful layout/typography/shape difference; simple color-only duplicates do not count.
2. Add at least **three genuinely useful widget families** beyond the existing seven where they can be implemented safely with real Android data and provider output. Good candidates: Photo, Notes and Countdown; World Clock is also valuable. Prioritize real clock/time designs. Do not invent dummy data to fill the catalogue.
3. Each widget card should show category, preview, supported size(s), and a clear Customize/Preview action. Let the user choose a design first, then customize only relevant settings.
4. Include practical per-widget customization: layout/size, background/material, opacity, tint, text/font, alignment, date/time format, corners and border, where appropriate to that widget.
5. Keep per-`appWidgetId` configuration independent. Adding or editing one widget must not change other instances.
6. Verify that the home launcher receives the same design and data shown by the truthful preview. Distinguish app preview from real launcher output.
7. Build actual RemoteViews/Glance layouts and provider behavior. Never claim a feature works just because a preview bitmap or provider class exists. Respect Android widget refresh limits, battery and lifecycle.
8. If a widget family cannot be completed honestly in this pass, do not show it as available; report the blocker and keep a clear “Coming later” state only if useful.

## H. Reference images — read and use them

Read `REFERENCE_INDEX.md` and inspect **every image file** in `design/references/incoming/`. It explains why each reference exists and gives the source URL.

Key new files:
- `ref_wallpaper_gallery_gazeo.png` — wallpaper gallery/grid hierarchy.
- `ref_glass_shapes_behance.jpg` — varied optical glass object shapes.
- `ref_minimal_clock_dribbble.png` — paired analog/digital lock-screen clock treatment.
- `ref_nothing_os_clock_widgets.png` — analog and dot-matrix time designs.
- `ref_flip_clock_widget.jpg` — flip clock layout.
- `ref_nothing_clock_design_concept.jpg` — digital, analog and world-clock layout.
- `ref_glass_widgets_kofi.png` — multiple widget families and sizes.
- `ref_material_glass_widgets_x.jpg` — variety of glass widget silhouettes.
- Existing `vyora_ref_liquid_glass.jpg` and `vyora_ref_widgets_viewport.jpg` are also relevant.

Use the images to study design principles, breadth and usability. Create an original VYORA style; do not copy any one reference.

## I. Verification — prove the user-visible change

Keep the established project/workspace. Do not discard existing uncommitted changes. No commits, pushes or deployments.

1. Recheck Git status and establish the baseline. Inspect all relevant source, data models, static bitmap generator, GLES/live renderer, WallpaperService, widget bitmap renderer, widget providers, configuration persistence and tests.
2. Reproduce the current circle issue. Capture/source-test each render path before making changes.
3. Implement the root-cause fix and the guided editor, then test:
   - Gallery preview with no optional glass layer.
   - Selected wallpaper detail preview with no optional glass layer.
   - Add one object; move/resize/change shape; save; reopen; object remains.
   - Add a second object; change/remove the first; second remains unchanged.
   - Remove all objects; save/reopen/apply; zero glass objects remain.
   - Switch between wallpapers; each retains its own settings.
   - Each clock style renders correctly in wallpaper and widget previews where supported.
   - 12/24-hour, AM/PM, seconds and date controls are accurate.
   - Widget instances retain separate styles/configuration.
   - Launcher widget output matches the claimed design as far as emulator/provider tests can demonstrate.
4. Add regression tests specifically asserting that default/clean wallpaper render contains no optional glass tile and that removing all objects does not reintroduce it through any export/apply path.
5. Run relevant unit tests, lint and a clean debug build. Inspect the build output and resulting APK timestamp/path.
6. Inspect actual screen screenshots/previews for Discover, Wallpapers, wallpaper customizer (empty/no-glass, one object, multiple objects), Clock & Time gallery, Widgets gallery and widget customizer. Use a lightweight emulator already configured if available. **Do not access the user's physical phone, USB, ADB, wireless debugging or scrcpy.** No physical-device verification in this task.
7. Compare the resulting Git diff: wallpaper engine, wallpaper editor, wallpaper assets/catalogue, clock/time renderer and widget gallery/provider logic must show substantive changes—not only colors or padding.
8. If time or a technical blocker prevents a requested feature, stop at a stable boundary and report it precisely. Do not substitute dummy UI or enter repeated speculative fix loops. After two unsuccessful focused attempts at the same defect, report the blocker.

## J. Acceptance checklist

- [ ] The unwanted generic glass circle/lens is absent by default from all wallpapers and all render/export/apply paths.
- [ ] “No glass” is a real persistent state, not a visual toggle that leaves a baked tile behind.
- [ ] Users can add several different glass shapes and independently select, edit, hide and remove each one.
- [ ] The wallpaper editor is a guided flow with one focused choice at a time; advanced controls are separate.
- [ ] Each selected wallpaper opens and customizes itself; settings remain per wallpaper.
- [ ] At least 20 distinct wallpaper designs are available, with real unique artwork.
- [ ] Clock & Time has a visible design gallery with multiple analog/digital layouts, and actual time previews.
- [ ] At least 20 distinct widget design presets across supported families and at least three new real widget families are implemented, or blockers are reported honestly.
- [ ] Widget sizes, settings, real provider rendering and per-instance persistence are verified.
- [ ] The app is noticeably different in actual screenshots; don't use a report or compile success as a substitute for that.
- [ ] No user changes were discarded; no commits, pushes or deployments.

## K. Final report

Report:
1. Why the user saw no meaningful change after the previous run.
2. The exact root cause of the persistent glass circle and the render paths fixed.
3. Before/after screenshots/previews and the screen/flow used to verify them.
4. New wallpaper count and actual new design categories/assets.
5. Clock/time design count and what each rendering path supports.
6. Widget design count, new functional families and real provider status.
7. Important changed files and focused test/build results.
8. Remaining limitations, including no physical-device test.
9. Git status/diff summary. Do not claim completion for anything not verified.

**Do the implementation now. Do not respond with another plan-only answer.**
