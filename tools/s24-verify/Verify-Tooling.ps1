<#
.SYNOPSIS
    Verifies Windows host testing tooling (V-R1.1) and Galaxy S24 launch/tab walkthrough (V-S24.1).
#>
[CmdletBinding()]
param(
    [string]$DeviceSerial = 'RZCYA0YRWDN',
    [string]$PackageName = 'com.prismstudio.personalization',
    [string]$AdbPath = '',
    [string]$ScrcpyPath = '',
    [string]$ApkPath = '',
    [string]$ReportDir = '',
    [bool]$GrantPermissions = $true,
    [switch]$InstallApk,
    [switch]$SkipDevice,
    [switch]$DryRun,
    [switch]$PassThru
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Import-Module (Join-Path $PSScriptRoot 'S24-Common.psm1') -Force

$suite = 'Tooling'
$results = New-Object System.Collections.Generic.List[object]
$resolvedReportDir = Resolve-ReportDirPath -ReportDir $ReportDir
$screenshotsDir = Join-Path $resolvedReportDir 'screenshots'

# 1. Host Checks (JAVA_HOME, ANDROID_HOME/adb, scrcpy, APK)
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$resolvedJava = Resolve-JavaPath
$javaStatus = 'FAIL'
$javaMsg = ''
if ([string]::IsNullOrWhiteSpace($resolvedJava)) {
    if ($DryRun) {
        $javaStatus = 'DRY_RUN'
        $javaMsg = 'DryRun: java.exe not found; JAVA_HOME wiring validated.'
    }
    else {
        $javaMsg = "java.exe not found (JAVA_HOME='$($env:JAVA_HOME)')."
    }
}
else {
    if ($DryRun) {
        $javaStatus = 'DRY_RUN'
        $javaMsg = "DryRun: resolved java.exe at $resolvedJava (JAVA_HOME='$($env:JAVA_HOME)')."
    }
    else {
        $jRes = Invoke-ExternalTool -FilePath $resolvedJava -Arguments @('-version') -TimeoutMs 15000
        $jOut = ($jRes.StdOut + "`n" + $jRes.StdErr).Trim()
        if ($jRes.ExitCode -eq 0 -and $jOut -match 'version\s+"21(\.|")') {
            $javaStatus = 'PASS'
            $firstLine = ($jOut -split "`r?`n")[0]
            $javaMsg = "JDK 21 verified ($firstLine) at $resolvedJava."
        }
        elseif ($jRes.ExitCode -eq 0) {
            $javaStatus = 'FAIL'
            $firstLine = ($jOut -split "`r?`n")[0]
            $javaMsg = "Expected JDK 21, found: $firstLine ($resolvedJava)."
        }
        else {
            $javaStatus = 'FAIL'
            $javaMsg = "java -version failed (ExitCode=$($jRes.ExitCode)): $jOut"
        }
    }
}
$sw.Stop()
$results.Add((New-VerifyResult -Suite $suite -Id 'TOOL-01' -Name 'JAVA_HOME & JDK 21' -Status $javaStatus -Message $javaMsg -DurationMs ([int]$sw.ElapsedMilliseconds)))

# TOOL-02: ANDROID_HOME & adb
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$resolvedAdb = $null
$adbStatus = 'FAIL'
$adbMsg = ''
try {
    $resolvedAdb = Resolve-AdbPath -AdbPath $AdbPath
    if ([string]::IsNullOrWhiteSpace($resolvedAdb)) {
        if ($DryRun) {
            $adbStatus = 'DRY_RUN'
            $adbMsg = "DryRun: adb.exe not found (ANDROID_HOME='$($env:ANDROID_HOME)'); path resolution exercised."
        }
        else {
            $adbMsg = "adb.exe not found (ANDROID_HOME='$($env:ANDROID_HOME)')."
        }
    }
    elseif ($DryRun) {
        $adbStatus = 'DRY_RUN'
        $adbMsg = "DryRun: resolved adb at $resolvedAdb (ANDROID_HOME='$($env:ANDROID_HOME)')."
    }
    else {
        $aRes = Invoke-Adb -AdbPath $resolvedAdb -Arguments @('version') -TimeoutMs 15000
        if ($aRes.ExitCode -eq 0 -and $aRes.StdOut -match 'Android Debug Bridge') {
            $adbStatus = 'PASS'
            $firstLine = ($aRes.StdOut.Trim() -split "`r?`n")[0]
            $adbMsg = "$firstLine ($resolvedAdb)."
        }
        else {
            $adbStatus = 'FAIL'
            $adbMsg = "adb version failed (ExitCode=$($aRes.ExitCode)): $($aRes.StdErr) $($aRes.StdOut)".Trim()
        }
    }
}
catch {
    $adbStatus = 'FAIL'
    $adbMsg = $_.Exception.Message
}
$sw.Stop()
$results.Add((New-VerifyResult -Suite $suite -Id 'TOOL-02' -Name 'ANDROID_HOME & ADB Version' -Status $adbStatus -Message $adbMsg -DurationMs ([int]$sw.ElapsedMilliseconds)))

# TOOL-03: scrcpy --version
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$resolvedScrcpy = $null
$scrcpyStatus = 'FAIL'
$scrcpyMsg = ''
try {
    $resolvedScrcpy = Resolve-ScrcpyPath -ScrcpyPath $ScrcpyPath
    if ([string]::IsNullOrWhiteSpace($resolvedScrcpy)) {
        if ($DryRun) {
            $scrcpyStatus = 'DRY_RUN'
            $scrcpyMsg = 'DryRun: scrcpy.exe not currently installed; path resolution and CLI wiring validated.'
        }
        else {
            $scrcpyStatus = 'FAIL'
            $scrcpyMsg = 'scrcpy.exe not found. Install scrcpy-win64-v5.1 to C:\Android\scrcpy\ or pass -ScrcpyPath.'
        }
    }
    elseif ($DryRun) {
        $scrcpyStatus = 'DRY_RUN'
        $scrcpyMsg = "DryRun: resolved scrcpy at $resolvedScrcpy."
    }
    else {
        $scRes = Invoke-Scrcpy -ScrcpyPath $resolvedScrcpy -Arguments @('--version') -TimeoutMs 15000
        $scOut = ($scRes.StdOut + "`n" + $scRes.StdErr).Trim()
        if ($scRes.ExitCode -eq 0 -and $scOut -match 'scrcpy\s+([0-9]+\.[0-9]+(?:\.[0-9]+)?)') {
            $verStr = $Matches[1]
            $major = [int](($verStr -split '\.')[0])
            if ($major -ge 3) {
                $scrcpyStatus = 'PASS'
                $scrcpyMsg = "scrcpy $verStr verified at $resolvedScrcpy."
            }
            else {
                $scrcpyStatus = 'WARN'
                $scrcpyMsg = "scrcpy $verStr is older than expected v3+/v5.1 ($resolvedScrcpy)."
            }
        }
        else {
            $scrcpyStatus = 'FAIL'
            $scrcpyMsg = "scrcpy --version failed (ExitCode=$($scRes.ExitCode)): $scOut"
        }
    }
}
catch {
    $scrcpyStatus = 'FAIL'
    $scrcpyMsg = $_.Exception.Message
}
$sw.Stop()
$results.Add((New-VerifyResult -Suite $suite -Id 'TOOL-03' -Name 'scrcpy Version Check' -Status $scrcpyStatus -Message $scrcpyMsg -DurationMs ([int]$sw.ElapsedMilliseconds)))

# TOOL-04: Debug APK Existence
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$resolvedApk = Resolve-ApkPath -ApkPath $ApkPath
$apkExists = (-not [string]::IsNullOrWhiteSpace($resolvedApk)) -and (Test-Path -LiteralPath $resolvedApk -PathType Leaf)
if ($DryRun) {
    $apkStatus = 'DRY_RUN'
    $apkMsg = if ($apkExists) {
        $sz = (Get-Item -LiteralPath $resolvedApk).Length
        "DryRun: APK found at $resolvedApk ($sz bytes)."
    }
    else {
        "DryRun: default APK path resolved to $resolvedApk (not yet built)."
    }
}
elseif ($apkExists) {
    $sz = (Get-Item -LiteralPath $resolvedApk).Length
    $apkStatus = 'PASS'
    $apkMsg = "Debug APK present at $resolvedApk ($sz bytes)."
}
else {
    $apkStatus = 'FAIL'
    $apkMsg = "Debug APK not found at $resolvedApk. Run .\gradlew.bat assembleDebug first."
}
$sw.Stop()
$results.Add((New-VerifyResult -Suite $suite -Id 'TOOL-04' -Name 'Debug APK Presence' -Status $apkStatus -Message $apkMsg -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $resolvedApk))

# 2. Device Checks (S24-01..S24-04)
if ($DryRun -or $SkipDevice) {
    $modeLabel = if ($DryRun) { 'DRY_RUN' } else { 'SKIPPED' }
    $reason = if ($DryRun) { 'Skipped in -DryRun mode (device checks never reported as PASS).' } else { 'Skipped due to -SkipDevice.' }
    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-01' -Name 'Galaxy S24 ADB Get-State' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-02' -Name 'APK Install / Package Verification' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-03' -Name 'Runtime Permissions Grant' -Status $modeLabel -Message $reason))
    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-04' -Name 'Cold Launch, Intro Skip, 5-Tab Walkthrough & Logcat' -Status $modeLabel -Message $reason))
}
else {
    if ([string]::IsNullOrWhiteSpace($resolvedAdb)) {
        $results.Add((New-VerifyResult -Suite $suite -Id 'S24-01' -Name 'Galaxy S24 ADB Get-State' -Status 'FAIL' -Message 'Cannot run device checks: adb.exe was not found.'))
    }
    else {
        # S24-01: Device online
        $sw = [System.Diagnostics.Stopwatch]::StartNew()
        $devCheck = Test-DeviceOnline -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial
        $sw.Stop()
        if (-not $devCheck.Online) {
            $results.Add((New-VerifyResult -Suite $suite -Id 'S24-01' -Name 'Galaxy S24 ADB Get-State' -Status 'FAIL' -Message $devCheck.Message -DurationMs ([int]$sw.ElapsedMilliseconds)))
            $results.Add((New-VerifyResult -Suite $suite -Id 'S24-02' -Name 'APK Install / Package Verification' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
            $results.Add((New-VerifyResult -Suite $suite -Id 'S24-03' -Name 'Runtime Permissions Grant' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
            $results.Add((New-VerifyResult -Suite $suite -Id 'S24-04' -Name 'Cold Launch, Intro Skip, 5-Tab Walkthrough & Logcat' -Status 'SKIPPED' -Message 'Skipped because target device is offline.'))
        }
        else {
            $results.Add((New-VerifyResult -Suite $suite -Id 'S24-01' -Name 'Galaxy S24 ADB Get-State' -Status 'PASS' -Message $devCheck.Message -DurationMs ([int]$sw.ElapsedMilliseconds)))

            # S24-02: Install or verify APK
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            $pmRes = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'pm', 'path', $PackageName) -TimeoutMs 15000
            $alreadyInstalled = ($pmRes.ExitCode -eq 0 -and $pmRes.StdOut -match 'package:')
            $shouldInstall = $InstallApk -or (-not $alreadyInstalled) -or (-not [string]::IsNullOrWhiteSpace($ApkPath))
            if ($shouldInstall -and $apkExists) {
                $instRes = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('install', '-r', '-d', $resolvedApk) -TimeoutMs 120000
                $pmAfter = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'pm', 'path', $PackageName) -TimeoutMs 15000
                $sw.Stop()
                if ($instRes.ExitCode -eq 0 -and $pmAfter.ExitCode -eq 0 -and $pmAfter.StdOut -match 'package:') {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-02' -Name 'APK Install / Package Verification' -Status 'PASS' -Message "Installed $resolvedApk; $($pmAfter.StdOut.Trim())." -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $resolvedApk))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-02' -Name 'APK Install / Package Verification' -Status 'FAIL' -Message "Install failed: $($instRes.StdErr) $($instRes.StdOut)".Trim() -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
            }
            elseif ($alreadyInstalled) {
                $sw.Stop()
                $results.Add((New-VerifyResult -Suite $suite -Id 'S24-02' -Name 'APK Install / Package Verification' -Status 'PASS' -Message "Package installed: $($pmRes.StdOut.Trim())." -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            else {
                $sw.Stop()
                $results.Add((New-VerifyResult -Suite $suite -Id 'S24-02' -Name 'APK Install / Package Verification' -Status 'FAIL' -Message "Package $PackageName not installed and APK not found at $resolvedApk." -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }

            # S24-03: Runtime permissions
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            if (-not $GrantPermissions) {
                $sw.Stop()
                $results.Add((New-VerifyResult -Suite $suite -Id 'S24-03' -Name 'Runtime Permissions Grant' -Status 'SKIPPED' -Message 'Skipped because -GrantPermissions:$false was specified.' -DurationMs ([int]$sw.ElapsedMilliseconds)))
            }
            else {
                $perms = @('android.permission.POST_NOTIFICATIONS', 'android.permission.READ_MEDIA_IMAGES', 'android.permission.ACCESS_COARSE_LOCATION')
                $permFailures = New-Object System.Collections.Generic.List[string]
                foreach ($perm in $perms) {
                    $gRes = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'pm', 'grant', $PackageName, $perm) -TimeoutMs 15000
                    if ($gRes.ExitCode -ne 0) {
                        $permFailures.Add("$perm ($($gRes.StdErr.Trim()) $($gRes.StdOut.Trim()))")
                    }
                }
                $sw.Stop()
                if ($permFailures.Count -eq 0) {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-03' -Name 'Runtime Permissions Grant' -Status 'PASS' -Message ("Granted: " + ($perms -join ', ')) -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
                else {
                    $results.Add((New-VerifyResult -Suite $suite -Id 'S24-03' -Name 'Runtime Permissions Grant' -Status 'WARN' -Message ("Permission grant warnings: " + ($permFailures -join '; ')) -DurationMs ([int]$sw.ElapsedMilliseconds)))
                }
            }

            # S24-04: Cold Launch, Intro Skip, 5-Tab Walkthrough, Screenshot & Logcat
            $sw = [System.Diagnostics.Stopwatch]::StartNew()
            [void](Clear-Logcat -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial)
            [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP') -TimeoutMs 10000)
            [void](Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'wm', 'dismiss-keyguard') -TimeoutMs 10000)

            $launchRes = Invoke-Adb -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Arguments @('shell', 'am', 'start', '-W', '-S', '-n', "$PackageName/.MainActivity") -TimeoutMs 30000
            Start-Sleep -Milliseconds 1500

            # Dismiss VyoraIntroScreen if Skip button is present
            $skipTap = Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern '^Skip$'
            if ($skipTap.Tapped) {
                Start-Sleep -Milliseconds 1000
            }

            $tabs = @('Discover', 'Wallpapers', 'Widgets', 'Create', 'My Studio')
            $visitedTabs = New-Object System.Collections.Generic.List[string]
            $missedTabs = New-Object System.Collections.Generic.List[string]
            $lastShot = ''

            foreach ($tab in $tabs) {
                $tap = Invoke-UiTapByMatch -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -Pattern ("^" + [regex]::Escape($tab) + "$")
                if ($tap.Tapped) {
                    $visitedTabs.Add($tab)
                    Start-Sleep -Milliseconds 700
                    $safeName = ($tab -replace '\s+', '_').ToLowerInvariant()
                    $shotPath = Join-Path $screenshotsDir "tooling_tab_$safeName.png"
                    $cap = Save-DeviceScreenshot -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -LocalPath $shotPath
                    if ($cap.Success) {
                        $lastShot = $shotPath
                    }
                }
                else {
                    $missedTabs.Add($tab)
                }
            }

            $logCheck = Test-LogcatClean -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName -SavePath (Join-Path $resolvedReportDir 'tooling-logcat.log')
            $sw.Stop()

            if ($launchRes.ExitCode -ne 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'S24-04' -Name 'Cold Launch, Intro Skip, 5-Tab Walkthrough & Logcat' -Status 'FAIL' -Message "am start failed: $($launchRes.StdErr) $($launchRes.StdOut)".Trim() -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $lastShot))
            }
            elseif (-not $logCheck.Clean) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'S24-04' -Name 'Cold Launch, Intro Skip, 5-Tab Walkthrough & Logcat' -Status 'FAIL' -Message $logCheck.Summary -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $lastShot))
            }
            elseif ($missedTabs.Count -gt 0) {
                $results.Add((New-VerifyResult -Suite $suite -Id 'S24-04' -Name 'Cold Launch, Intro Skip, 5-Tab Walkthrough & Logcat' -Status 'FAIL' -Message ("Clean logcat, but failed to tap tabs: " + ($missedTabs -join ', ') + ". Visited: " + ($visitedTabs -join ', ')) -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $lastShot))
            }
            else {
                $results.Add((New-VerifyResult -Suite $suite -Id 'S24-04' -Name 'Cold Launch, Intro Skip, 5-Tab Walkthrough & Logcat' -Status 'PASS' -Message ("Cold launch OK, intro handled (tappedSkip=$($skipTap.Tapped)), visited all 5 tabs, " + $logCheck.Summary) -DurationMs ([int]$sw.ElapsedMilliseconds) -EvidencePath $lastShot))
            }
        }
    }
}

$arrResults = $results.ToArray()
if ($PassThru) {
    return $arrResults
}

$mode = if ($DryRun) { 'DRY_RUN' } elseif ($SkipDevice) { 'SKIP_DEVICE' } else { 'LIVE' }
$rep = Write-VerifyReport -ReportDir $resolvedReportDir -SuiteName $suite -Results $arrResults -DeviceSerial $DeviceSerial -PackageName $PackageName -Mode $mode -FilePrefix 's24-tooling-report'
Write-Host "Tooling report written: $($rep.MarkdownPath)"
if ($rep.Summary.fail -gt 0) {
    exit 1
}
exit 0
