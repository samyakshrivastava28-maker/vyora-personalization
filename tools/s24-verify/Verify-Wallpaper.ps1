<#
.SYNOPSIS
    Verifies VyoraLiveWallpaperService on Galaxy S24 (V-S24.3):
    CHANGE_LIVE_WALLPAPER, dumpsys wallpaper, lock/unlock, rotation, touch,
    Battery Saver (low_power + battery unplug/reset in try/finally), and PSS leak sampling.
#>
[CmdletBinding()]
param(
    [string]$DeviceSerial = 'RZCYA0YRWDN',
    [string]$PackageName = 'com.prismstudio.personalization',
    [string]$AdbPath = '',
    [string]$ScrcpyPath = '',
    [string]$ApkPath = '',
    [string]$ReportDir = '',
    [ValidateRange(1, 200)]
    [int]$MemCycles = 10,
    [double]$MaxPssGrowthPct = 35.0,
    [int]$MaxPssDeltaKb = 81920,
    [switch]$SkipDevice,
    [switch]$DryRun,
    [switch]$PassThru
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Import-Module (Join-Path $PSScriptRoot 'S24-Common.psm1') -Force

$suite = 'Wallpaper'
$results = New-Object System.Collections.Generic.List[object]
$resolvedReportDir = Resolve-ReportDirPath -ReportDir $ReportDir
$screenshotsDir = Join-Path $resolvedReportDir 'screenshots'

if ($DryRun -or $SkipDevice) {
    $modeLabel = if ($DryRun) { 'DRY_RUN' } else { 'SKIPPED' }
    $reason = if ($DryRun) { "Skipped in -DryRun mode (MemCycles=$MemCycles; device checks never reported as PASS)." } else { "Skipped due to -SkipDevice (MemCycles=$MemCycles)." }
    $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-01' -Name 'VyoraLiveWallpaperService Activation & dumpsys wallpaper' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-02' -Name "Lock/Unlock, Rotation, Touch & $MemCycles-Cycle PSS Leak Check" -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-03' -Name 'Battery Saver (low_power) & gfxinfo Framestats Check' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-04' -Name 'Live Wallpaper Phase Logcat Cleanliness' -Status $modeLabel -Message $reason))
}
else {
    $resolvedAdb = $null
    try {
        $resolvedAdb = Resolve-AdbPath -AdbPath $AdbPath
    }
    catch {
        $resolvedAdb = $null
    }

    if ([string]::IsNullOrWhiteSpace($resolvedAdb)) {
        $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-01' -Name 'VyoraLiveWallpaperService Activation & dumpsys wallpaper' -Status 'FAIL' -Message 'adb.exe not found.'))
    }
    else {
        $devCheck = Test-DeviceOnline -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial
        if (-not $devCheck.Online) {
            $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-01' -Name 'VyoraLiveWallpaperService Activation & dumpsys wallpaper' -Status 'FAIL' -Message $devCheck.Message))
            $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-02' -Name "Lock/Unlock, Rotation, Touch & $MemCycles-Cycle PSS Leak Check" -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
            $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-03' -Name 'Battery Saver (low_power) & gfxinfo Framestats Check' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
            $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-04' -Name 'Live Wallpaper Phase Logcat Cleanliness' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
        }
        else {
            [void](Clear-Logcat -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial)

            # WAL-01: Activate / inspect VyoraLiveWallpaperService
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP') -TimeoutMs 10000)
            [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'wm', 'dismiss-keyguard') -TimeoutMs 10000)

            $component = "$PackageName/$PackageName.wallpaper.VyoraLiveWallpaperService"
            $pickerRes = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @(
                'shell', 'am', 'start', '-W',
                '-a', 'android.service.wallpaper.CHANGE_LIVE_WALLPAPER',
                '--es', 'android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT', $component
            ) -TimeoutMs 20000
            Start-Sleep -Milliseconds 1200

            # Attempt to tap OneUI / AOSP "Set wallpaper" button if displayed
            $setTap = Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^(Set wallpaper|Set as wallpaper|Apply|Done)$'
            if ($setTap.Tapped) {
                Start-Sleep -Milliseconds 800
                [void](Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^(Home screen|Home and lock screens|Apply|OK)$')
                Start-Sleep -Milliseconds 800
            }

            $wpDump = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'wallpaper') -TimeoutMs 20000
            $wpShot = Join-Path $screenshotsDir 'wallpaper_live_active.png'
            [void](Save-DeviceScreenshot -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -LocalPath $wpShot)
            $sw.Stop()

            $serviceActive = ($wpDump.ExitCode -eq 0) -and ($wpDump.StdOut -match 'VyoraLiveWallpaperService')
            if ($pickerRes.ExitCode -eq 0 -and $serviceActive) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-01' -Name 'VyoraLiveWallpaperService Activation & dumpsys wallpaper' -Status 'PASS' -Message 'dumpsys wallpaper confirms VyoraLiveWallpaperService active.' -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $wpShot))
            }
            elseif ($pickerRes.ExitCode -eq 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-01' -Name 'VyoraLiveWallpaperService Activation & dumpsys wallpaper' -Status 'FAIL' -Message 'Wallpaper picker launched, but VyoraLiveWallpaperService was not found in dumpsys wallpaper output.' -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $wpShot))
            }
            else {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-01' -Name 'VyoraLiveWallpaperService Activation & dumpsys wallpaper' -Status 'FAIL' -Message "Failed to launch CHANGE_LIVE_WALLPAPER: $($pickerRes.StdErr) $($pickerRes.StdOut)".Trim() -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }

            # WAL-02: Multi-cycle lock/unlock, rotation, touch, and meminfo PSS leak check
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $origAccel = (Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'get', 'system', 'accelerometer_rotation') -TimeoutMs 10000).StdOut.Trim()
            $origUserRot = (Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'get', 'system', 'user_rotation') -TimeoutMs 10000).StdOut.Trim()
            if ($origAccel -notmatch '^[01]$') { $origAccel = '1' }
            if ($origUserRot -notmatch '^[0-3]$') { $origUserRot = '0' }

            $pssSamples = New-Object System.Collections.Generic.List[int]
            $cycleError = ''

            try {
                for ($i = 1; $i -le $MemCycles; $i++) {
                    [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'keyevent', 'KEYCODE_SLEEP') -TimeoutMs 10000)
                    Start-Sleep -Milliseconds 350
                    [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP') -TimeoutMs 10000)
                    [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'wm', 'dismiss-keyguard') -TimeoutMs 10000)

                    [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'put', 'system', 'accelerometer_rotation', '0') -TimeoutMs 10000)
                    [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'put', 'system', 'user_rotation', '1') -TimeoutMs 10000)
                    Start-Sleep -Milliseconds 250
                    [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'put', 'system', 'user_rotation', '0') -TimeoutMs 10000)

                    [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'swipe', '540', '1600', '540', '600', '250') -TimeoutMs 10000)
                    Start-Sleep -Milliseconds 300

                    $mem = Get-AppMemInfoPssKb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName
                    if ($mem.Found) {
                        $pssSamples.Add($mem.TotalPssKb)
                    }
                    else {
                        $cycleError = "Cycle ${i}: unable to parse TOTAL PSS from dumpsys meminfo ($($mem.Error))."
                        break
                    }
                }
            }
            catch {
                $cycleError = $_.Exception.Message
            }
            finally {
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'put', 'system', 'user_rotation', $origUserRot) -TimeoutMs 10000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'put', 'system', 'accelerometer_rotation', $origAccel) -TimeoutMs 10000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP') -TimeoutMs 10000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'wm', 'dismiss-keyguard') -TimeoutMs 10000)
            }

            $sw.Stop()
            if (-not [string]::IsNullOrWhiteSpace($cycleError) -or $pssSamples.Count -eq 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-02' -Name "Lock/Unlock, Rotation, Touch & $MemCycles-Cycle PSS Leak Check" -Status 'FAIL' -Message "Stress/PSS check failed: $cycleError" -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            else {
                $baselineIdx = if ($pssSamples.Count -ge 3) { 1 } else { 0 }
                $baselineKb = [double]$pssSamples[$baselineIdx]
                $finalKb = [double]$pssSamples[$pssSamples.Count - 1]
                $maxKb = [double](($pssSamples | Measure-Object -Maximum).Maximum)
                $deltaKb = [int]($finalKb - $baselineKb)
                $growthPct = if ($baselineKb -gt 0) { [math]::Round((($finalKb - $baselineKb) / $baselineKb) * 100.0, 2) } else { 0.0 }

                $sampleSummary = ($pssSamples -join ',')
                $msg = "Cycles=$($pssSamples.Count), Baseline=${baselineKb}KB, Final=${finalKb}KB, Max=${maxKb}KB, Delta=${deltaKb}KB (${growthPct}%). Samples=[$sampleSummary]"
                if ($growthPct -gt $MaxPssGrowthPct -and $deltaKb -gt $MaxPssDeltaKb) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-02' -Name "Lock/Unlock, Rotation, Touch & $MemCycles-Cycle PSS Leak Check" -Status 'FAIL' -Message "Unbounded memory growth detected! $msg" -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-02' -Name "Lock/Unlock, Rotation, Touch & $MemCycles-Cycle PSS Leak Check" -Status 'PASS' -Message $msg -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
            }

            # WAL-03: Battery Saver toggle + gfxinfo framestats (try/finally restores low_power & battery)
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $bsStatus = 'FAIL'
            $bsMsg = ''
            $gfxLog = Join-Path $resolvedReportDir 'wallpaper-gfxinfo.log'
            try {
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'gfxinfo', $PackageName, 'reset') -TimeoutMs 15000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'unplug') -TimeoutMs 15000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'put', 'global', 'low_power', '1') -TimeoutMs 15000)
                Start-Sleep -Milliseconds 600

                $lpVal = (Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'get', 'global', 'low_power') -TimeoutMs 10000).StdOut.Trim()
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'swipe', '540', '1500', '540', '500', '300') -TimeoutMs 10000)
                Start-Sleep -Milliseconds 1200

                $gfx = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'gfxinfo', $PackageName, 'framestats') -TimeoutMs 20000
                $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
                [System.IO.File]::WriteAllText($gfxLog, $gfx.StdOut, $utf8NoBom)

                if ($lpVal -eq '1' -and $gfx.ExitCode -eq 0) {
                    $bsStatus = 'PASS'
                    $bsMsg = "Battery Saver verified (low_power=1 while unplugged); gfxinfo framestats captured."
                }
                else {
                    $bsStatus = 'FAIL'
                    $bsMsg = "Battery Saver check failed (low_power='$lpVal', gfxExit=$($gfx.ExitCode))."
                }
            }
            catch {
                $bsStatus = 'FAIL'
                $bsMsg = $_.Exception.Message
            }
            finally {
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'settings', 'put', 'global', 'low_power', '0') -TimeoutMs 15000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'reset') -TimeoutMs 15000)
            }
            $sw.Stop()
            $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-03' -Name 'Battery Saver (low_power) & gfxinfo Framestats Check' -Status $bsStatus -Message $bsMsg -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $gfxLog))

            # WAL-04: Clean logcat check
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $wpLogPath = Join-Path $resolvedReportDir 'wallpaper-logcat.log'
            $logCheck = Test-LogcatClean -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName -SavePath $wpLogPath
            $sw.Stop()
            $walLogStatus = if ($logCheck.Clean) { 'PASS' } else { 'FAIL' }
            $results.Add((New-VerifyResult -Suite $suite -Id 'WAL-04' -Name 'Live Wallpaper Phase Logcat Cleanliness' -Status $walLogStatus -Message $logCheck.Summary -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $wpLogPath))
        }
    }
}

$arrResults = $results.ToArray()
if ($PassThru) {
    return $arrResults
}

$mode = if ($DryRun) { 'DRY_RUN' } elseif ($SkipDevice) { 'SKIP_DEVICE' } else { 'LIVE' }
$rep = Write-VerifyReport -ReportDir $resolvedReportDir -SuiteName $suite -Results $arrResults -DeviceSerial $DeviceSerial -PackageName $PackageName -Mode $mode -FilePrefix 's24-wallpaper-report'
Write-Host "Wallpaper report written: $($rep.MarkdownPath)"
if ($rep.Summary.fail -gt 0) {
    exit 1
}
exit 0
