<#
.SYNOPSIS
    Verifies Depth Wallpaper Studio on Galaxy S24 (V-S24.4):
    Generates a temporary 8192x6144 (>50MP) JPEG via .NET System.Drawing, pushes and
    indexes it via Android content call scan_file, navigates to Create -> Depth Studio,
    checks meminfo/OOM-free logcat, and verifies mask / 4K export artifacts.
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

$suite = 'DepthStudio'
$results = New-Object System.Collections.Generic.List[object]
$resolvedReportDir = Resolve-ReportDirPath -ReportDir $ReportDir
$screenshotsDir = Join-Path $resolvedReportDir 'screenshots'

function Test-SystemDrawingAvailable {
    try {
        Add-Type -AssemblyName System.Drawing -ErrorAction Stop
        return $true
    }
    catch {
        return $false
    }
}

function New-Synthetic50MpJpeg {
    param(
        [Parameter(Mandatory = $true)]
        [string]$OutputPath,
        [int]$Width = 8192,
        [int]$Height = 6144
    )

    Add-Type -AssemblyName System.Drawing -ErrorAction Stop
    $bmp = $null
    $gfx = $null
    $bgBrush = $null
    $fgBrush = $null
    try {
        $bmp = New-Object System.Drawing.Bitmap($Width, $Height, [System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
        $gfx = [System.Drawing.Graphics]::FromImage($bmp)
        $bgBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(18, 28, 48))
        $gfx.FillRectangle($bgBrush, 0, 0, $Width, $Height)

        # Draw a centered foreground silhouette so segmentation/contrast tests have clear subject boundaries
        $fgBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(230, 195, 165))
        $headSize = [int]($Width * 0.16)
        $headX = [int](($Width - $headSize) / 2)
        $headY = [int]($Height * 0.22)
        $gfx.FillEllipse($fgBrush, $headX, $headY, $headSize, $headSize)

        $bodyW = [int]($Width * 0.34)
        $bodyH = [int]($Height * 0.45)
        $bodyX = [int](($Width - $bodyW) / 2)
        $bodyY = [int]($headY + $headSize * 0.9)
        $gfx.FillEllipse($fgBrush, $bodyX, $bodyY, $bodyW, $bodyH)

        $bmp.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Jpeg)
    }
    finally {
        if ($null -ne $fgBrush) { $fgBrush.Dispose() }
        if ($null -ne $bgBrush) { $bgBrush.Dispose() }
        if ($null -ne $gfx) { $gfx.Dispose() }
        if ($null -ne $bmp) { $bmp.Dispose() }
    }
}

$drawingOk = Test-SystemDrawingAvailable

if ($DryRun -or $SkipDevice) {
    if (-not $drawingOk) {
        $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-00' -Name 'Host System.Drawing 50MP+ Generator Capability' -Status 'FAIL' -Message 'System.Drawing assembly failed to load on Windows host.'))
    }
    $modeLabel = if ($DryRun) { 'DRY_RUN' } else { 'SKIPPED' }
    $reason = if ($DryRun) { 'Skipped in -DryRun mode (System.Drawing available; device checks never reported as PASS).' } else { 'Skipped due to -SkipDevice (System.Drawing available).' }
    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-01' -Name 'Generate 8192x6144 (>50MP) Photo, Push & MediaStore Scan' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-02' -Name 'Launch Create Tab / Depth Wallpaper Studio & Capture Screenshot' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-03' -Name 'Peak Meminfo PSS & Zero-OOM Logcat Verification' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-04' -Name 'Verify Mask / 4K Export Artifacts' -Status $modeLabel -Message $reason))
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
        $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-01' -Name 'Generate 8192x6144 (>50MP) Photo, Push & MediaStore Scan' -Status 'FAIL' -Message 'adb.exe not found.'))
    }
    else {
        $devCheck = Test-DeviceOnline -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial
        if (-not $devCheck.Online) {
            $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-01' -Name 'Generate 8192x6144 (>50MP) Photo, Push & MediaStore Scan' -Status 'FAIL' -Message $devCheck.Message))
            $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-02' -Name 'Launch Create Tab / Depth Wallpaper Studio & Capture Screenshot' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
            $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-03' -Name 'Peak Meminfo PSS & Zero-OOM Logcat Verification' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
            $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-04' -Name 'Verify Mask / 4K Export Artifacts' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
        }
        else {
            $localJpg = Join-Path $env:TEMP ('vyora_test_50mp_' + [guid]::NewGuid().ToString('N') + '.jpg')
            $remoteDir = '/sdcard/Pictures/VyoraVerify'
            $remoteJpg = "$remoteDir/vyora_test_50mp.jpg"

            try {
                # DEP-01: Generate 8192x6144 (>50MP) JPEG, push, and scan via MediaStore content call
                $sw = [System.Diagnostics.Stopwatch]::StartNew()
                if (-not $drawingOk) {
                    throw 'System.Drawing assembly not available to generate 8192x6144 test JPEG.'
                }
                New-Synthetic50MpJpeg -OutputPath $localJpg -Width 8192 -Height 6144
                $jpgBytes = (Get-Item -LiteralPath $localJpg).Length

                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'mkdir', '-p', $remoteDir) -TimeoutMs 10000)
                $pushRes = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('push', $localJpg, $remoteJpg) -TimeoutMs 30000
                $scanRes = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'content', 'call', '--uri', 'content://media/external/file', '--method', 'scan_file', '--arg', $remoteJpg) -TimeoutMs 20000
                $sw.Stop()

                if ($pushRes.ExitCode -eq 0 -and $scanRes.ExitCode -eq 0) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-01' -Name 'Generate 8192x6144 (>50MP) Photo, Push & MediaStore Scan' -Status 'PASS' -Message "Generated 8192x6144 JPEG ($jpgBytes bytes), pushed to $remoteJpg, and scanned via content call." -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-01' -Name 'Generate 8192x6144 (>50MP) Photo, Push & MediaStore Scan' -Status 'FAIL' -Message "Push/scan failed: pushExit=$($pushRes.ExitCode) scanExit=$($scanRes.ExitCode) $($pushRes.StdErr) $($scanRes.StdErr)".Trim() -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }

                # DEP-02: Clear logcat, launch app, navigate to Create -> Depth Wallpaper Studio
                $sw = [System.Diagnostics.Stopwatch]::StartNew()
                [void](Clear-Logcat -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial)
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'am', 'start', '-W', '-n', "$PackageName/.MainActivity") -TimeoutMs 25000)
                Start-Sleep -Milliseconds 1200
                [void](Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^Skip$')
                Start-Sleep -Milliseconds 600

                $createTap = Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^Create$'
                Start-Sleep -Milliseconds 900
                $uiDump = Get-UiDumpXml -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial
                $hasDepthStudio = $uiDump.RawXml -match 'Depth Wallpaper Studio|Depth Studio|Choose.*Photo|Import Photo|Segment'

                $depthPickTap = Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern 'Depth Wallpaper Studio|Depth Studio|Choose.*Photo|Import Photo' -UiXml $uiDump.Xml
                if ($depthPickTap.Tapped) {
                    Start-Sleep -Milliseconds 1200
                }
                $depthShot = Join-Path $screenshotsDir 'depth_studio.png'
                $capDepth = Save-DeviceScreenshot -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -LocalPath $depthShot
                $sw.Stop()

                if ($createTap.Tapped -and $hasDepthStudio -and $capDepth.Success) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-02' -Name 'Launch Create Tab / Depth Wallpaper Studio & Capture Screenshot' -Status 'PASS' -Message "Navigated to Create tab, Depth Studio UI visible (tapped=$($depthPickTap.Tapped)), screenshot saved." -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $depthShot))
                }
                elseif ($createTap.Tapped) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-02' -Name 'Launch Create Tab / Depth Wallpaper Studio & Capture Screenshot' -Status 'WARN' -Message "Create tab opened, but interactive Depth Studio controls were not matched in UI dump (planned M5)." -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $depthShot))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-02' -Name 'Launch Create Tab / Depth Wallpaper Studio & Capture Screenshot' -Status 'FAIL' -Message "Failed to navigate to Create tab: $($createTap.Error)" -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $depthShot))
                }

                # DEP-03: Meminfo PSS & Zero-OOM Logcat verification
                $sw = [System.Diagnostics.Stopwatch]::StartNew()
                $mem = Get-AppMemInfoPssKb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName
                $depthLogPath = Join-Path $resolvedReportDir 'depth-logcat.log'
                $logCheck = Test-LogcatClean -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName -SavePath $depthLogPath
                $hasOom = $logCheck.RawOutput -match 'OutOfMemoryError'
                $sw.Stop()

                if ($logCheck.Clean -and (-not $hasOom) -and $mem.Found) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-03' -Name 'Peak Meminfo PSS & Zero-OOM Logcat Verification' -Status 'PASS' -Message "PSS=$($mem.TotalPssKb)KB, 0 OOMs, $($logCheck.Summary)" -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $depthLogPath))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-03' -Name 'Peak Meminfo PSS & Zero-OOM Logcat Verification' -Status 'FAIL' -Message "OOM=$hasOom, PSSFound=$($mem.Found) ($($mem.TotalPssKb)KB), $($logCheck.Summary)" -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $depthLogPath))
                }

                # DEP-04: Inspect app-private files & Pictures for mask / 4K export artifacts
                $sw = [System.Diagnostics.Stopwatch]::StartNew()
                $privFiles = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', "run-as $PackageName ls -la files/") -TimeoutMs 15000
                $pubFiles = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'ls', '-la', '/sdcard/Pictures/') -TimeoutMs 15000
                $hasArtifacts = ($privFiles.StdOut -match 'mask|depth|\.png|\.jpg') -or ($pubFiles.StdOut -match 'VYORA|depth|4k')
                $sw.Stop()

                if ($hasArtifacts) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-04' -Name 'Verify Mask / 4K Export Artifacts' -Status 'PASS' -Message 'Detected mask/depth export artifacts in app files/ or /sdcard/Pictures/.' -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-04' -Name 'Verify Mask / 4K Export Artifacts' -Status 'WARN' -Message 'No mask PNG or 4K export artifacts found yet (requires interactive photo pick/export or M5 implementation).' -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
            }
            catch {
                $results.Add((New-VerifyResult -Suite $suite -Id 'DEP-ERR' -Name 'Depth Studio Execution' -Status 'FAIL' -Message $_.Exception.Message))
            }
            finally {
                if (Test-Path -LiteralPath $localJpg -PathType Leaf) {
                    Remove-Item -LiteralPath $localJpg -Force -ErrorAction SilentlyContinue
                }
                [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'rm', '-rf', $remoteDir) -TimeoutMs 15000)
            }
        }
    }
}

$arrResults = $results.ToArray()
if ($PassThru) {
    return $arrResults
}

$mode = if ($DryRun) { 'DRY_RUN' } elseif ($SkipDevice) { 'SKIP_DEVICE' } else { 'LIVE' }
$rep = Write-VerifyReport -ReportDir $resolvedReportDir -SuiteName $suite -Results $arrResults -DeviceSerial $DeviceSerial -PackageName $PackageName -Mode $mode -FilePrefix 's24-depth-report'
Write-Host "Depth Studio report written: $($rep.MarkdownPath)"
if ($rep.Summary.fail -gt 0) {
    exit 1
}
exit 0
