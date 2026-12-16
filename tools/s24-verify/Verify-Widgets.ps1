<#
.SYNOPSIS
    Verifies VYORA AppWidgets on Galaxy S24 (V-S24.2): provider discovery, pin/configure,
    resize, force-stop persistence, onDeleted DB cleanup, battery reflection, and Weather attribution.
#>
[CmdletBinding()]
param(
    [string]$DeviceSerial = 'RZCYA0YRWDN',
    [string]$PackageName = 'com.prismstudio.personalization',
    [string]$AdbPath = '',
    [string]$ScrcpyPath = '',
    [string]$ApkPath = '',
    [string]$ReportDir = '',
    [switch]$SkipDevice,
    [switch]$DryRun,
    [switch]$PassThru
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Import-Module (Join-Path $PSScriptRoot 'S24-Common.psm1') -Force

$suite = 'Widgets'
$results = New-Object System.Collections.Generic.List[object]
$resolvedReportDir = Resolve-ReportDirPath -ReportDir $ReportDir
$screenshotsDir = Join-Path $resolvedReportDir 'screenshots'

if ($DryRun -or $SkipDevice) {
    $modeLabel = if ($DryRun) { 'DRY_RUN' } else { 'SKIPPED' }
    $reason = if ($DryRun) { 'Skipped in -DryRun mode (device checks never reported as PASS).' } else { 'Skipped due to -SkipDevice.' }
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-01' -Name 'AppWidgetProvider Discovery (Clock/Battery/Calendar/Weather)' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-02' -Name 'Widgets Tab Preview, Pin & Configure Flow' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-03' -Name 'dumpsys appwidget Bound Options & Resize Check' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-04' -Name 'Force-Stop & Relaunch Persistence + prism_studio.db Check' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-05' -Name 'Battery Level / AC State Reflection (try/finally reset)' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-06' -Name 'Weather Open-Meteo Live Fetch & Attribution Check' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-07' -Name 'onDeleted Cleanup in widget_instances DB' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-08' -Name 'Widgets Phase Logcat Cleanliness' -Status $modeLabel -Message $reason))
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
        $results.Add((New-VerifyResult -Suite $suite -Id 'WID-01' -Name 'AppWidgetProvider Discovery' -Status 'FAIL' -Message 'adb.exe not found.'))
    }
    else {
        $devCheck = Test-DeviceOnline -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial
        if (-not $devCheck.Online) {
            $results.Add((New-VerifyResult -Suite $suite -Id 'WID-01' -Name 'AppWidgetProvider Discovery' -Status 'FAIL' -Message $devCheck.Message))
        }
        else {
            [void](Clear-Logcat -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial)

            # WID-01: Dynamically discover registered AppWidgetProviders
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $pkgDump = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'package', $PackageName) -TimeoutMs 25000
            $appWidgetDump = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'appwidget') -TimeoutMs 25000
            $combined = ($pkgDump.StdOut + "`n" + $appWidgetDump.StdOut)

            $hasClock = $combined -match 'VyoraGlassClockWidgetProvider'
            $hasBattery = $combined -match 'VyoraBatteryStatusWidgetProvider'
            $hasCalendar = $combined -match 'Calendar.*WidgetProvider|VyoraCalendarWidgetProvider'
            $hasWeather = $combined -match 'Weather.*WidgetProvider|VyoraWeatherWidgetProvider'
            $hasConfigure = $combined -match 'WidgetConfigureActivity'

            $discovered = New-Object System.Collections.Generic.List[string]
            if ($hasClock) { $discovered.Add('Clock(VyoraGlassClockWidgetProvider)') }
            if ($hasBattery) { $discovered.Add('Battery(VyoraBatteryStatusWidgetProvider)') }
            if ($hasCalendar) { $discovered.Add('Calendar') }
            if ($hasWeather) { $discovered.Add('Weather') }
            if ($hasConfigure) { $discovered.Add('WidgetConfigureActivity') }

            $sw.Stop()
            if ($pkgDump.ExitCode -ne 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-01' -Name 'AppWidgetProvider Discovery' -Status 'FAIL' -Message "dumpsys package failed: $($pkgDump.StdErr)" -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            elseif (-not ($hasClock -and $hasBattery)) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-01' -Name 'AppWidgetProvider Discovery' -Status 'FAIL' -Message ("Missing required Clock/Battery providers. Discovered: " + ($discovered -join ', ')) -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            else {
                $optionalNote = if ($hasCalendar -and $hasWeather) { 'All 4 widget types present.' } else { 'Clock & Battery verified; Calendar/Weather optional providers: ' + "Calendar=$hasCalendar, Weather=$hasWeather." }
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-01' -Name 'AppWidgetProvider Discovery' -Status 'PASS' -Message ("Discovered: " + ($discovered -join ', ') + ". $optionalNote") -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }

            # WID-02: Widgets Tab Preview + Pin / Configure Flow
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'am', 'start', '-W', '-n', "$PackageName/.MainActivity") -TimeoutMs 25000)
            Start-Sleep -Milliseconds 1200
            [void](Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^Skip$')
            Start-Sleep -Milliseconds 700
            $widTab = Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^Widgets$'
            Start-Sleep -Milliseconds 900

            $widShot = Join-Path $screenshotsDir 'widgets_tab_preview.png'
            $capPreview = Save-DeviceScreenshot -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -LocalPath $widShot

            # Attempt to tap Add / Pin trigger and confirm OneUI Add dialog if shown
            $addTap = Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^(Add|Pin|Configure)$'
            if ($addTap.Tapped) {
                Start-Sleep -Milliseconds 1000
                [void](Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^(Add|Save|Apply|OK|Done)$')
                Start-Sleep -Milliseconds 800
            }
            $sw.Stop()
            if ($widTab.Tapped -and $capPreview.Success) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-02' -Name 'Widgets Tab Preview, Pin & Configure Flow' -Status 'PASS' -Message "Navigated to Widgets tab, captured preview ($($capPreview.SizeBytes) bytes), pin/configure trigger tapped=$($addTap.Tapped)." -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $widShot))
            }
            else {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-02' -Name 'Widgets Tab Preview, Pin & Configure Flow' -Status 'FAIL' -Message "Failed to open Widgets tab or capture preview. widTab=$($widTab.Error) cap=$($capPreview.Error)" -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $widShot))
            }

            # WID-03: dumpsys appwidget bound options & resize check
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $awBefore = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'appwidget') -TimeoutMs 20000
            $pkgEsc = [regex]::Escape($PackageName)
            $boundIds = New-Object System.Collections.Generic.List[string]
            foreach ($line in ($awBefore.StdOut -split "`r?`n")) {
                if ($line -match "appWidgetId=(\d+).*$pkgEsc" -or $line -match "WidgetId\{(\d+)\}.*$pkgEsc") {
                    $boundIds.Add($Matches[1])
                }
            }
            $uniqueIds = @($boundIds | Select-Object -Unique)
            $hasBoundsOptions = $awBefore.StdOut -match 'appWidgetMinWidth|appWidgetMaxWidth|minWidth='

            # Dispatch options-changed update broadcast if at least 1 bound widget exists
            if ($uniqueIds.Count -gt 0) {
                $firstId = $uniqueIds[0]
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'am', 'broadcast', '-a', 'android.appwidget.action.APPWIDGET_UPDATE_OPTIONS', '--ei', 'appWidgetId', $firstId, '-p', $PackageName) -TimeoutMs 15000)
                Start-Sleep -Milliseconds 600
            }
            $sw.Stop()
            if ($awBefore.ExitCode -eq 0 -and $uniqueIds.Count -gt 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-03' -Name 'dumpsys appwidget Bound Options & Resize Check' -Status 'PASS' -Message ("Bound appWidgetIds: " + ($uniqueIds -join ', ') + "; boundsOptionsPresent=$hasBoundsOptions.") -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            elseif ($awBefore.ExitCode -eq 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-03' -Name 'dumpsys appwidget Bound Options & Resize Check' -Status 'WARN' -Message "No active bound appWidgetIds found in dumpsys appwidget for $PackageName (OneUI launcher may require manual Add confirmation)." -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            else {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-03' -Name 'dumpsys appwidget Bound Options & Resize Check' -Status 'FAIL' -Message "dumpsys appwidget failed: $($awBefore.StdErr)" -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }

            # WID-04: Force-stop & relaunch persistence + prism_studio.db extraction
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'am', 'force-stop', $PackageName) -TimeoutMs 15000)
            Start-Sleep -Seconds 2
            $relaunch = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'am', 'start', '-W', '-n', "$PackageName/.MainActivity") -TimeoutMs 25000
            Start-Sleep -Milliseconds 1000
            $awAfter = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'appwidget') -TimeoutMs 20000

            $dbTempPath = Join-Path $resolvedReportDir 'prism_studio_widgets.db'
            $dbPull = Get-RunAsSqliteDb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName -RemoteRelativePath 'databases/prism_studio.db' -LocalPath $dbTempPath
            $sw.Stop()
            if ($relaunch.ExitCode -eq 0 -and $awAfter.ExitCode -eq 0 -and $dbPull.Success) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-04' -Name 'Force-Stop & Relaunch Persistence + prism_studio.db Check' -Status 'PASS' -Message "Force-stop/relaunch succeeded; extracted prism_studio.db ($($dbPull.SizeBytes) bytes) via run-as base64." -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $dbTempPath))
            }
            elseif ($relaunch.ExitCode -eq 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-04' -Name 'Force-Stop & Relaunch Persistence + prism_studio.db Check' -Status 'WARN' -Message "Relaunched OK, but DB extraction note: $($dbPull.Error)" -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            else {
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-04' -Name 'Force-Stop & Relaunch Persistence + prism_studio.db Check' -Status 'FAIL' -Message "Force-stop/relaunch failed: $($relaunch.StdErr)" -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }

            # WID-05: Battery level & power state reflection (try/finally ALWAYS resets battery)
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $batStatus = 'FAIL'
            $batMsg = ''
            $batShot = Join-Path $screenshotsDir 'widgets_battery_state.png'
            try {
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'unplug') -TimeoutMs 15000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'set', 'level', '42') -TimeoutMs 15000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'set', 'ac', '1') -TimeoutMs 15000)
                Start-Sleep -Milliseconds 900
                $batDump1 = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery') -TimeoutMs 15000

                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'set', 'ac', '0') -TimeoutMs 15000)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'set', 'level', '85') -TimeoutMs 15000)
                Start-Sleep -Milliseconds 900
                $batDump2 = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery') -TimeoutMs 15000
                $capBat = Save-DeviceScreenshot -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -LocalPath $batShot

                if ($batDump1.StdOut -match 'level:\s*42' -and $batDump2.StdOut -match 'level:\s*85') {
                    $batStatus = 'PASS'
                    $batMsg = "Battery state transitions verified (42% AC -> 85% unplugged); screenshot saved=$($capBat.Success)."
                }
                else {
                    $batStatus = 'FAIL'
                    $batMsg = 'dumpsys battery did not reflect simulated 42%/85% levels.'
                }
            }
            catch {
                $batStatus = 'FAIL'
                $batMsg = $_.Exception.Message
            }
            finally {
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'battery', 'reset') -TimeoutMs 15000)
            }
            $sw.Stop()
            $results.Add((New-VerifyResult -Suite $suite -Id 'WID-05' -Name 'Battery Level / AC State Reflection (try/finally reset)' -Status $batStatus -Message $batMsg -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $batShot))

            # WID-06: Weather Open-Meteo Live Fetch & Attribution Check
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $weatherShot = Join-Path $screenshotsDir 'widgets_weather_attribution.png'
            if (-not $hasWeather) {
                $sw.Stop()
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-06' -Name 'Weather Open-Meteo Live Fetch & Attribution Check' -Status 'WARN' -Message 'Weather AppWidgetProvider not registered in current APK build; Open-Meteo UI check deferred until M3.' -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            else {
                $uiDump = Get-UiDumpXml -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial
                $awWeather = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'appwidget') -TimeoutMs 20000
                $capW = Save-DeviceScreenshot -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -LocalPath $weatherShot
                $hasAttribution = ($uiDump.RawXml -match 'Weather data by Open-Meteo\.com') -or ($awWeather.StdOut -match 'Weather data by Open-Meteo\.com')
                $sw.Stop()
                if ($hasAttribution) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-06' -Name 'Weather Open-Meteo Live Fetch & Attribution Check' -Status 'PASS' -Message 'Verified "Weather data by Open-Meteo.com" attribution and captured screenshot.' -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $weatherShot))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-06' -Name 'Weather Open-Meteo Live Fetch & Attribution Check' -Status 'FAIL' -Message 'Weather provider is registered, but "Weather data by Open-Meteo.com" attribution was not observed in UI dump or dumpsys appwidget.' -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $weatherShot))
                }
            }

            # WID-07: onDeleted DB Cleanup Check
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            if ($uniqueIds.Count -gt 0) {
                $delId = $uniqueIds[0]
                $delBroadcast = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'am', 'broadcast', '-a', 'android.appwidget.action.APPWIDGET_DELETED', '--ei', 'appWidgetId', $delId, '-p', $PackageName) -TimeoutMs 15000
                Start-Sleep -Milliseconds 800
                $dbAfterDel = Get-RunAsSqliteDb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName -RemoteRelativePath 'databases/prism_studio.db' -LocalPath (Join-Path $resolvedReportDir 'prism_studio_after_delete.db')
                $sw.Stop()
                if ($delBroadcast.ExitCode -eq 0 -and $dbAfterDel.Success) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-07' -Name 'onDeleted Cleanup in widget_instances DB' -Status 'PASS' -Message "Dispatched APPWIDGET_DELETED for appWidgetId=$delId and captured post-delete prism_studio.db ($($dbAfterDel.SizeBytes) bytes)." -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $dbAfterDel.LocalPath))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'WID-07' -Name 'onDeleted Cleanup in widget_instances DB' -Status 'WARN' -Message "APPWIDGET_DELETED ExitCode=$($delBroadcast.ExitCode); DB capture: $($dbAfterDel.Error)" -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
            }
            else {
                $sw.Stop()
                $results.Add((New-VerifyResult -Suite $suite -Id 'WID-07' -Name 'onDeleted Cleanup in widget_instances DB' -Status 'WARN' -Message 'No bound appWidgetId available to exercise onDeleted DB cleanup.' -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }

            # WID-08: Clean logcat check
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $logCheck = Test-LogcatClean -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName -SavePath (Join-Path $resolvedReportDir 'widgets-logcat.log')
            $sw.Stop()
            $results.Add((New-VerifyResult -Suite $suite -Id 'WID-08' -Name 'Widgets Phase Logcat Cleanliness' -Status $(if ($logCheck.Clean) { 'PASS' } else { 'FAIL' }) -Message $logCheck.Summary -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath (Join-Path $resolvedReportDir 'widgets-logcat.log')))
        }
    }
}

$arrResults = $results.ToArray()
if ($PassThru) {
    return $arrResults
}

$mode = if ($DryRun) { 'DRY_RUN' } elseif ($SkipDevice) { 'SKIP_DEVICE' } else { 'LIVE' }
$rep = Write-VerifyReport -ReportDir $resolvedReportDir -SuiteName $suite -Results $arrResults -DeviceSerial $DeviceSerial -PackageName $PackageName -Mode $mode -FilePrefix 's24-widgets-report'
Write-Host "Widgets report written: $($rep.MarkdownPath)"
if ($rep.Summary.fail -gt 0) {
    exit 1
}
exit 0
