# VYORA Galaxy S24 (`RZCYA0YRWDN`) Real-Device Verification Suite

Windows PowerShell 5.1 + ADB + `scrcpy` v5.1 verification scripts for VYORA (`com.prismstudio.personalization`) on Samsung Galaxy S24 (`RZCYA0YRWDN`).

## Prerequisites (Windows 11 / PowerShell 5.1)

- **PowerShell**: Windows PowerShell 5.1 (`powershell.exe`)
- **Java**: JDK 21 (`JAVA_HOME=c:\Android\jdk21\jdk-21.0.12.1+1`)
- **Android SDK & ADB**: `ANDROID_HOME=c:\Android` (`C:\Android\platform-tools\adb.exe`)
- **scrcpy**: `scrcpy` v5.1 extracted to `C:\Android\scrcpy\scrcpy.exe` (or `C:\Android\scrcpy-win64-v5.1\scrcpy.exe`, `$env:SCRCPY_HOME`, or on `PATH`)
- **Device**: Samsung Galaxy S24 (`RZCYA0YRWDN`) connected over USB with **USB Debugging** enabled and authorized (`adb -s RZCYA0YRWDN get-state` returns `device`).

## Scripts

| Script | Purpose | Requirement |
|--------|---------|-------------|
| `S24-Common.psm1` | Shared PS 5.1 module (`ProcessStartInfo` runner, `adb`/`scrcpy` resolution, `logcat` guard, `meminfo`, `screencap`, `uiautomator`, `run-as base64` DB pull, JSON/MD report writer) | Shared infra |
| `Verify-Tooling.ps1` | Verifies JDK 21, `ANDROID_HOME`/`adb`, `scrcpy --version`, debug APK, device online, APK install, runtime permissions, cold launch, intro Skip, 5-tab walkthrough, clean `logcat` | `V-R1.1`, `V-S24.1` |
| `Verify-Widgets.ps1` | Discovers `AppWidgetProvider`s (Clock, Battery, Calendar, Weather), exercises `Widgets` tab & pin/configure flow, `dumpsys appwidget`, `force-stop` persistence + `prism_studio.db`, `dumpsys battery` transitions (restored in `finally`), Weather Open-Meteo attribution, `onDeleted` DB check | `V-S24.2` |
| `Verify-Wallpaper.ps1` | Exercises `VyoraLiveWallpaperService` via `CHANGE_LIVE_WALLPAPER` + `dumpsys wallpaper`, lock/unlock, rotation, swipe, Battery Saver (`low_power` + `dumpsys battery unplug` restored in `finally`), 10-cycle `dumpsys meminfo` PSS leak check + `gfxinfo` | `V-S24.3` |
| `Verify-DepthStudio.ps1` | Generates temporary `8192x6144` (>50MP) JPEG, pushes & scans via `content call scan_file`, navigates to `Create` -> Depth Studio, verifies peak PSS & 0 OOMs in `logcat`, checks mask/4K export artifacts, cleans up temp files in `finally` | `V-S24.4` |
| `Verify-S24All.ps1` | Master orchestrator running selected suites and emitting timestamped JSON + Markdown reports under `tools\s24-verify\reports\` | All |

## Usage Examples

### 1. Dry-Run (AST + Wiring + Report Self-Test, No Device Needed)
Validates PS 5.1 syntax of all `.ps1`/`.psm1` files, exercises path/parameter wiring, and generates a report with device checks marked `DRY_RUN` (never `PASS`):
```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\s24-verify\Verify-S24All.ps1 -DryRun
```

### 2. Host Tooling Only (`-SkipDevice`)
Runs real host checks (`JAVA_HOME`, `adb version`, `scrcpy --version`, debug APK presence) while marking device checks `SKIPPED`. Exits non-zero if any host check fails (e.g., if `scrcpy` is missing):
```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\s24-verify\Verify-S24All.ps1 -SkipDevice
```

### 3. Live Galaxy S24 Full Verification
Runs all 4 suites against connected device `RZCYA0YRWDN`. Fails fast with exit code `1` if the device is offline/unauthorized:
```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\s24-verify\Verify-S24All.ps1 -DeviceSerial RZCYA0YRWDN
```

### 4. Run Specific Suites or Custom Paths
```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\s24-verify\Verify-S24All.ps1 `
    -Suites Tooling,Widgets `
    -AdbPath C:\Android\platform-tools\adb.exe `
    -ScrcpyPath C:\Android\scrcpy\scrcpy.exe `
    -MemCycles 10
```

### 5. Live Mirroring With `scrcpy` v5.1
```powershell
C:\Android\scrcpy\scrcpy.exe --serial=RZCYA0YRWDN --no-audio --stay-awake --max-size=1080
```

## Report Interpretation

Reports are written to `tools\s24-verify\reports\`:
- `s24-verify-report-<timestamp>.json` — Machine-readable summary (`schemaVersion`, `overallStatus`, `summary`, per-check `results`)
- `s24-verify-report-<timestamp>.md` — Human-readable Markdown summary table + logcat summary
- `screenshots\*.png` — Captured via `screencap -p` -> `adb pull` (never stdout-corrupted)
- `*-logcat.log` — Captured `*:E AndroidRuntime:E` logs

Check statuses:
- `PASS`: Verified live (or host/AST check passed).
- `FAIL`: Verification failed or device offline in live mode (causes non-zero exit code `1`).
- `SKIPPED`: Intentionally bypassed via `-SkipDevice` or skipped because a prerequisite failed.
- `DRY_RUN`: Exercised in `-DryRun` mode only (never counted as `PASS`).
- `WARN`: Non-fatal observation (e.g., optional M3/M5 widget/UI not yet present in current APK build).

## Troubleshooting

- **Device offline / `error: device 'RZCYA0YRWDN' not found`**: Check USB cable, unlock S24 screen, accept RSA USB debugging prompt, and confirm `C:\Android\platform-tools\adb.exe devices -l`.
- **OneUI Widget Pin / Live Wallpaper Dialog**: Samsung OneUI may display an interactive confirmation prompt (`Add` or `Set wallpaper`). Scripts attempt automatic `uiautomator` tap matching; if OneUI layout differs, confirm manually on the mirrored `scrcpy` window.
- **Interrupted Battery / Rotation Test**: Scripts wrap `dumpsys battery`, `low_power`, and `user_rotation` in `try/finally`, so cleanup runs automatically even on errors. To manually reset:
  ```powershell
  C:\Android\platform-tools\adb.exe -s RZCYA0YRWDN shell dumpsys battery reset
  C:\Android\platform-tools\adb.exe -s RZCYA0YRWDN shell settings put global low_power 0
  C:\Android\platform-tools\adb.exe -s RZCYA0YRWDN shell settings put system accelerometer_rotation 1
  ```
