<#
.SYNOPSIS
    Master orchestrator for Galaxy S24 (RZCYA0YRWDN) real-device verification.
    Runs Tooling, Widgets, Wallpaper, and DepthStudio verification suites, aggregates
    logcat error summaries, and writes structured JSON + Markdown reports.
#>
[CmdletBinding()]
param(
    [string]$DeviceSerial = 'RZCYA0YRWDN',
    [string]$PackageName = 'com.prismstudio.personalization',
    [string]$AdbPath = '',
    [string]$ScrcpyPath = '',
    [string]$ApkPath = '',
    [string]$ReportDir = '',
    [string[]]$Suites = @('Tooling', 'Widgets', 'Wallpaper', 'DepthStudio'),
    [int]$MemCycles = 10,
    [switch]$SkipDevice,
    [switch]$DryRun
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Import-Module (Join-Path $PSScriptRoot 'S24-Common.psm1') -Force

$resolvedReportDir = Resolve-ReportDirPath -ReportDir $ReportDir
$allResults = New-Object System.Collections.Generic.List[object]

# Normalize comma-separated or array -Suites inputs cleanly for PS 5.1 -File invocations
$normalizedSuites = @($Suites | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne '' })
$validSuites = @('Tooling', 'Widgets', 'Wallpaper', 'DepthStudio')
foreach ($s in $normalizedSuites) {
    if ($validSuites -notcontains $s) {
        Write-Error "Unknown suite '$s'. Valid suites: $($validSuites -join ', ')"
        exit 2
    }
}

$suiteScripts = @{
    'Tooling'     = Join-Path $PSScriptRoot 'Verify-Tooling.ps1'
    'Widgets'     = Join-Path $PSScriptRoot 'Verify-Widgets.ps1'
    'Wallpaper'   = Join-Path $PSScriptRoot 'Verify-Wallpaper.ps1'
    'DepthStudio' = Join-Path $PSScriptRoot 'Verify-DepthStudio.ps1'
}

$mode = if ($DryRun) { 'DRY_RUN' } elseif ($SkipDevice) { 'SKIP_DEVICE' } else { 'LIVE' }
$logcatSummary = ''

if ($DryRun) {
    # 1. Validate PowerShell 5.1 AST/syntax across all .ps1 and .psm1 files in tools/s24-verify/
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $scriptFiles = @(Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.ps*1' -File)
    $parseErrors = New-Object System.Collections.Generic.List[string]
    foreach ($file in $scriptFiles) {
        $errs = $null
        $tokens = $null
        [void][System.Management.Automation.Language.Parser]::ParseFile($file.FullName, [ref]$tokens, [ref]$errs)
        if ($null -ne $errs -and @($errs).Count -gt 0) {
            foreach ($e in $errs) {
                $parseErrors.Add("$($file.Name):$($e.Extent.StartLineNumber): $($e.Message)")
            }
        }
    }
    $sw.Stop()
    if ($parseErrors.Count -eq 0) {
        $allResults.Add((New-VerifyResult -Suite 'Orchestrator' -Id 'AST-01' -Name 'PowerShell 5.1 AST Syntax Validation' -Status 'PASS' -Message "Parsed $($scriptFiles.Count) script/module file(s) with 0 syntax errors." -DurationMs ([int]$sw.ElapsedMilliseconds)))
    }
    else {
        $allResults.Add((New-VerifyResult -Suite 'Orchestrator' -Id 'AST-01' -Name 'PowerShell 5.1 AST Syntax Validation' -Status 'FAIL' -Message ($parseErrors -join ' | ') -DurationMs ([int]$sw.ElapsedMilliseconds)))
    }

    # 2. Invoke each selected suite with -DryRun -PassThru
    foreach ($s in $normalizedSuites) {
        $scriptPath = $suiteScripts[$s]
        $params = @{
            DeviceSerial = $DeviceSerial
            PackageName  = $PackageName
            AdbPath      = $AdbPath
            ScrcpyPath   = $ScrcpyPath
            ApkPath      = $ApkPath
            ReportDir    = $resolvedReportDir
            DryRun       = $true
            PassThru     = $true
        }
        if ($s -eq 'Wallpaper') {
            $params['MemCycles'] = $MemCycles
        }
        $subResults = & $scriptPath @params
        foreach ($r in @($subResults)) {
            $allResults.Add($r)
        }
    }
}
elseif ($SkipDevice) {
    foreach ($s in $normalizedSuites) {
        $scriptPath = $suiteScripts[$s]
        $params = @{
            DeviceSerial = $DeviceSerial
            PackageName  = $PackageName
            AdbPath      = $AdbPath
            ScrcpyPath   = $ScrcpyPath
            ApkPath      = $ApkPath
            ReportDir    = $resolvedReportDir
            SkipDevice   = $true
            PassThru     = $true
        }
        if ($s -eq 'Wallpaper') {
            $params['MemCycles'] = $MemCycles
        }
        $subResults = & $scriptPath @params
        foreach ($r in @($subResults)) {
            $allResults.Add($r)
        }
    }
}
else {
    # Live mode: check adb & device online upfront; NEVER fake pass when offline!
    $resolvedAdb = $null
    $adbErr = ''
    try {
        $resolvedAdb = Resolve-AdbPath -AdbPath $AdbPath
    }
    catch {
        $adbErr = $_.Exception.Message
    }

    if ([string]::IsNullOrWhiteSpace($resolvedAdb)) {
        $msg = if ([string]::IsNullOrWhiteSpace($adbErr)) { 'adb.exe not found; live verification cannot run.' } else { $adbErr }
        $allResults.Add((New-VerifyResult -Suite 'Orchestrator' -Id 'LIVE-01' -Name 'ADB & Target Device Online Check' -Status 'FAIL' -Message $msg))
    }
    else {
        $devCheck = Test-DeviceOnline -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial
        if (-not $devCheck.Online) {
            $allResults.Add((New-VerifyResult -Suite 'Orchestrator' -Id 'LIVE-01' -Name 'ADB & Target Device Online Check' -Status 'FAIL' -Message $devCheck.Message))
        }
        else {
            $allResults.Add((New-VerifyResult -Suite 'Orchestrator' -Id 'LIVE-01' -Name 'ADB & Target Device Online Check' -Status 'PASS' -Message $devCheck.Message))
            [void](Clear-Logcat -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial)

            foreach ($s in $normalizedSuites) {
                $scriptPath = $suiteScripts[$s]
                $params = @{
                    DeviceSerial = $DeviceSerial
                    PackageName  = $PackageName
                    AdbPath      = $resolvedAdb
                    ScrcpyPath   = $ScrcpyPath
                    ApkPath      = $ApkPath
                    ReportDir    = $resolvedReportDir
                    PassThru     = $true
                }
                if ($s -eq 'Wallpaper') {
                    $params['MemCycles'] = $MemCycles
                }
                $subResults = & $scriptPath @params
                foreach ($r in @($subResults)) {
                    $allResults.Add($r)
                }
            }

            $allLogPath = Join-Path $resolvedReportDir 's24-all-logcat-errors.log'
            $logCheck = Test-LogcatClean -AdbPath $resolvedAdb -DeviceSerial $DeviceSerial -PackageName $PackageName -SavePath $allLogPath
            $logStatus = if ($logCheck.Clean) { 'PASS' } else { 'FAIL' }
            $allResults.Add((New-VerifyResult -Suite 'Orchestrator' -Id 'LIVE-LOGCAT' -Name 'Aggregate Logcat *:E / AndroidRuntime Check' -Status $logStatus -Message $logCheck.Summary -EvidencePath $allLogPath))
            $logcatSummary = $logCheck.Summary
        }
    }
}

$finalResults = $allResults.ToArray()
$rep = Write-VerifyReport -ReportDir $resolvedReportDir -SuiteName 'S24-All' -Results $finalResults -DeviceSerial $DeviceSerial -PackageName $PackageName -Mode $mode -FilePrefix 's24-verify-report' -LogcatSummary $logcatSummary

Write-Host "S24 Verification [$mode] -> Overall: $($rep.OverallStatus) | Total=$($rep.Summary.total) PASS=$($rep.Summary.pass) FAIL=$($rep.Summary.fail) SKIPPED=$($rep.Summary.skipped) DRY_RUN=$($rep.Summary.dryRun) WARN=$($rep.Summary.warn)"
Write-Host "JSON Report:     $($rep.JsonPath)"
Write-Host "Markdown Report: $($rep.MarkdownPath)"

if ($rep.Summary.fail -gt 0) {
    exit 1
}
exit 0
