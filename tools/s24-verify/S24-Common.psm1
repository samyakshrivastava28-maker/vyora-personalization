# S24-Common.psm1
# Shared Windows PowerShell 5.1 helpers for Samsung Galaxy S24 (RZCYA0YRWDN) verification.
# Strictly compatible with Windows PowerShell 5.1 (no PS 7+ syntax).

Set-StrictMode -Version Latest

function ConvertTo-QuotedArgumentString {
    [CmdletBinding()]
    param(
        [string[]]$Arguments = @()
    )

    if ($null -eq $Arguments -or @($Arguments).Count -eq 0) {
        return ''
    }

    $quoted = New-Object System.Collections.Generic.List[string]
    foreach ($arg in $Arguments) {
        if ($null -eq $arg) {
            $quoted.Add('""')
            continue
        }
        $s = [string]$arg
        if ($s.Length -eq 0) {
            $quoted.Add('""')
            continue
        }
        if ($s -match '[\s"]') {
            # Escape backslashes before double quotes, then escape double quotes
            $escaped = [System.Text.RegularExpressions.Regex]::Replace($s, '(\\*)"', '$1$1\"')
            $escaped = [System.Text.RegularExpressions.Regex]::Replace($escaped, '(\\+)$', '$1$1')
            $quoted.Add('"' + $escaped + '"')
        }
        else {
            $quoted.Add($s)
        }
    }
    return ($quoted -join ' ')
}

function Invoke-ExternalTool {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$FilePath,

        [string[]]$Arguments = @(),

        [int]$TimeoutMs = 60000,

        [string]$WorkingDirectory = ''
    )

    $sw = [System.Diagnostics.Stopwatch]::StartNew()

    if ([string]::IsNullOrWhiteSpace($FilePath)) {
        $sw.Stop()
        return [pscustomobject]@{
            FilePath   = $FilePath
            Arguments  = @($Arguments)
            ExitCode   = -1
            StdOut     = ''
            StdErr     = 'FilePath was null or empty.'
            TimedOut   = $false
            DurationMs = [int]$sw.ElapsedMilliseconds
        }
    }

    $execPath = $FilePath
    $execArgs = @($Arguments)
    $ext = [System.IO.Path]::GetExtension($FilePath)

    if ($ext -ieq '.ps1') {
        $psExe = Join-Path $PSHOME 'powershell.exe'
        if (-not (Test-Path -LiteralPath $psExe -PathType Leaf)) {
            $psExe = 'powershell.exe'
        }
        $wrapped = New-Object System.Collections.Generic.List[string]
        $wrapped.Add('-NoProfile')
        $wrapped.Add('-InputFormat')
        $wrapped.Add('None')
        $wrapped.Add('-ExecutionPolicy')
        $wrapped.Add('Bypass')
        $wrapped.Add('-File')
        $wrapped.Add($FilePath)
        foreach ($a in $execArgs) {
            $wrapped.Add($a)
        }
        $execPath = $psExe
        $execArgs = $wrapped.ToArray()
    }
    elseif ($ext -ieq '.cmd' -or $ext -ieq '.bat') {
        $cmdExe = $env:ComSpec
        if ([string]::IsNullOrWhiteSpace($cmdExe)) {
            $cmdExe = 'cmd.exe'
        }
        $innerLine = '"' + $FilePath + '"'
        $argStr = ConvertTo-QuotedArgumentString -Arguments $execArgs
        if (-not [string]::IsNullOrWhiteSpace($argStr)) {
            $innerLine = $innerLine + ' ' + $argStr
        }
        $execPath = $cmdExe
        $rawCmdLine = '/d /c "' + $innerLine + '"'
    }

    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $execPath
    if ($ext -ieq '.cmd' -or $ext -ieq '.bat') {
        $psi.Arguments = $rawCmdLine
    }
    else {
        $psi.Arguments = ConvertTo-QuotedArgumentString -Arguments $execArgs
    }
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.CreateNoWindow = $true
    $psi.StandardOutputEncoding = [System.Text.Encoding]::UTF8
    $psi.StandardErrorEncoding = [System.Text.Encoding]::UTF8

    if (-not [string]::IsNullOrWhiteSpace($WorkingDirectory) -and (Test-Path -LiteralPath $WorkingDirectory -PathType Container)) {
        $psi.WorkingDirectory = $WorkingDirectory
    }

    $proc = New-Object System.Diagnostics.Process
    $proc.StartInfo = $psi

    $timedOut = $false
    $exitCode = -1
    $stdOut = ''
    $stdErr = ''

    try {
        [void]$proc.Start()
        $outTask = $proc.StandardOutput.ReadToEndAsync()
        $errTask = $proc.StandardError.ReadToEndAsync()

        $exited = $proc.WaitForExit($TimeoutMs)
        if (-not $exited) {
            $timedOut = $true
            try { $proc.Kill() } catch {}
            try { [void][System.Threading.Tasks.Task]::WaitAll(@([System.Threading.Tasks.Task]$outTask, [System.Threading.Tasks.Task]$errTask), 2000) } catch {}
        }
        else {
            $proc.WaitForExit()
            [void][System.Threading.Tasks.Task]::WaitAll(@([System.Threading.Tasks.Task]$outTask, [System.Threading.Tasks.Task]$errTask), 5000)
            $exitCode = $proc.ExitCode
        }

        if ($outTask.IsCompleted -and -not $outTask.IsFaulted) {
            $stdOut = $outTask.Result
        }
        if ($errTask.IsCompleted -and -not $errTask.IsFaulted) {
            $stdErr = $errTask.Result
        }
        if ($timedOut) {
            $stdErr = ($stdErr + "`nProcess timed out after $TimeoutMs ms.").Trim()
        }
    }
    catch {
        $stdErr = $_.Exception.Message
        $exitCode = -1
    }
    finally {
        $proc.Dispose()
        $sw.Stop()
    }

    return [pscustomobject]@{
        FilePath   = $FilePath
        Arguments  = @($Arguments)
        ExitCode   = $exitCode
        StdOut     = $stdOut
        StdErr     = $stdErr
        TimedOut   = $timedOut
        DurationMs = [int]$sw.ElapsedMilliseconds
    }
}

function Resolve-AdbPath {
    [CmdletBinding()]
    param(
        [string]$AdbPath = ''
    )

    if (-not [string]::IsNullOrWhiteSpace($AdbPath)) {
        if (Test-Path -LiteralPath $AdbPath -PathType Leaf) {
            return (Resolve-Path -LiteralPath $AdbPath).Path
        }
        $cmd = Get-Command -Name $AdbPath -ErrorAction SilentlyContinue
        if ($null -ne $cmd) {
            return $cmd.Source
        }
        throw "Specified AdbPath not found: $AdbPath"
    }

    $candidates = New-Object System.Collections.Generic.List[string]
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
        $pt = Join-Path $env:ANDROID_HOME 'platform-tools'
        $candidates.Add((Join-Path $pt 'adb.exe'))
    }
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_SDK_ROOT)) {
        $pt2 = Join-Path $env:ANDROID_SDK_ROOT 'platform-tools'
        $candidates.Add((Join-Path $pt2 'adb.exe'))
    }
    $candidates.Add('C:\Android\platform-tools\adb.exe')

    foreach ($c in $candidates) {
        if (Test-Path -LiteralPath $c -PathType Leaf) {
            return $c
        }
    }

    $onPath = Get-Command -Name 'adb.exe' -ErrorAction SilentlyContinue
    if ($null -eq $onPath) {
        $onPath = Get-Command -Name 'adb' -ErrorAction SilentlyContinue
    }
    if ($null -ne $onPath) {
        return $onPath.Source
    }

    return $null
}

function Resolve-ScrcpyPath {
    [CmdletBinding()]
    param(
        [string]$ScrcpyPath = ''
    )

    if (-not [string]::IsNullOrWhiteSpace($ScrcpyPath)) {
        if (Test-Path -LiteralPath $ScrcpyPath -PathType Leaf) {
            return (Resolve-Path -LiteralPath $ScrcpyPath).Path
        }
        $cmd = Get-Command -Name $ScrcpyPath -ErrorAction SilentlyContinue
        if ($null -ne $cmd) {
            return $cmd.Source
        }
        throw "Specified ScrcpyPath not found: $ScrcpyPath"
    }

    $candidates = New-Object System.Collections.Generic.List[string]
    if (-not [string]::IsNullOrWhiteSpace($env:SCRCPY_HOME)) {
        $candidates.Add((Join-Path $env:SCRCPY_HOME 'scrcpy.exe'))
    }
    $candidates.Add('C:\Android\scrcpy\scrcpy.exe')
    $candidates.Add('C:\Android\scrcpy-win64-v5.1\scrcpy.exe')
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
        $scDir = Join-Path $env:ANDROID_HOME 'scrcpy'
        $candidates.Add((Join-Path $scDir 'scrcpy.exe'))
    }

    foreach ($c in $candidates) {
        if (Test-Path -LiteralPath $c -PathType Leaf) {
            return $c
        }
    }

    $onPath = Get-Command -Name 'scrcpy.exe' -ErrorAction SilentlyContinue
    if ($null -eq $onPath) {
        $onPath = Get-Command -Name 'scrcpy' -ErrorAction SilentlyContinue
    }
    if ($null -ne $onPath) {
        return $onPath.Source
    }

    return $null
}

function Resolve-JavaPath {
    [CmdletBinding()]
    param()

    if (-not [string]::IsNullOrWhiteSpace($env:JAVA_HOME)) {
        $binDir = Join-Path $env:JAVA_HOME 'bin'
        $javaExe = Join-Path $binDir 'java.exe'
        if (Test-Path -LiteralPath $javaExe -PathType Leaf) {
            return $javaExe
        }
    }

    $fallback = 'C:\Android\jdk21\jdk-21.0.12.1+1\bin\java.exe'
    if (Test-Path -LiteralPath $fallback -PathType Leaf) {
        return $fallback
    }

    $onPath = Get-Command -Name 'java.exe' -ErrorAction SilentlyContinue
    if ($null -ne $onPath) {
        return $onPath.Source
    }
    return $null
}

function Resolve-Sqlite3Path {
    [CmdletBinding()]
    param(
        [string]$AdbPath = ''
    )

    $candidates = New-Object System.Collections.Generic.List[string]
    if (-not [string]::IsNullOrWhiteSpace($AdbPath)) {
        $adbDir = Split-Path -Parent $AdbPath
        if (-not [string]::IsNullOrWhiteSpace($adbDir)) {
            $candidates.Add((Join-Path $adbDir 'sqlite3.exe'))
        }
    }
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
        $pt = Join-Path $env:ANDROID_HOME 'platform-tools'
        $candidates.Add((Join-Path $pt 'sqlite3.exe'))
    }
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_SDK_ROOT)) {
        $pt2 = Join-Path $env:ANDROID_SDK_ROOT 'platform-tools'
        $candidates.Add((Join-Path $pt2 'sqlite3.exe'))
    }
    $candidates.Add('C:\Android\platform-tools\sqlite3.exe')

    foreach ($c in $candidates) {
        if (Test-Path -LiteralPath $c -PathType Leaf) {
            return $c
        }
    }

    $onPath = Get-Command -Name 'sqlite3.exe' -ErrorAction SilentlyContinue
    if ($null -eq $onPath) {
        $onPath = Get-Command -Name 'sqlite3' -ErrorAction SilentlyContinue
    }
    if ($null -ne $onPath) {
        return $onPath.Source
    }
    return $null
}

function Resolve-ApkPath {
    [CmdletBinding()]
    param(
        [string]$ApkPath = '',
        [string]$RepoRoot = ''
    )

    if (-not [string]::IsNullOrWhiteSpace($ApkPath)) {
        if (Test-Path -LiteralPath $ApkPath -PathType Leaf) {
            return (Resolve-Path -LiteralPath $ApkPath).Path
        }
        return $ApkPath
    }

    if ([string]::IsNullOrWhiteSpace($RepoRoot)) {
        $toolsDir = Split-Path -Parent $PSScriptRoot
        $RepoRoot = Split-Path -Parent $toolsDir
    }

    $p = Join-Path $RepoRoot 'app'
    $p = Join-Path $p 'build'
    $p = Join-Path $p 'outputs'
    $p = Join-Path $p 'apk'
    $p = Join-Path $p 'debug'
    $p = Join-Path $p 'app-debug.apk'
    return $p
}

function Resolve-ReportDirPath {
    [CmdletBinding()]
    param(
        [string]$ReportDir = ''
    )

    if ([string]::IsNullOrWhiteSpace($ReportDir)) {
        $ReportDir = Join-Path $PSScriptRoot 'reports'
    }
    if (-not (Test-Path -LiteralPath $ReportDir -PathType Container)) {
        [void](New-Item -ItemType Directory -Path $ReportDir -Force)
    }
    return (Resolve-Path -LiteralPath $ReportDir).Path
}

function Invoke-Adb {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [string]$DeviceSerial = '',

        [Parameter(Mandatory = $true)]
        [string[]]$Arguments,

        [int]$TimeoutMs = 60000
    )

    $fullArgs = New-Object System.Collections.Generic.List[string]
    if (-not [string]::IsNullOrWhiteSpace($DeviceSerial)) {
        $fullArgs.Add('-s')
        $fullArgs.Add($DeviceSerial)
    }
    foreach ($a in $Arguments) {
        $fullArgs.Add($a)
    }
    return Invoke-ExternalTool -FilePath $AdbPath -Arguments $fullArgs.ToArray() -TimeoutMs $TimeoutMs
}

function Invoke-Scrcpy {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$ScrcpyPath,

        [Parameter(Mandatory = $true)]
        [string[]]$Arguments,

        [int]$TimeoutMs = 30000
    )

    return Invoke-ExternalTool -FilePath $ScrcpyPath -Arguments $Arguments -TimeoutMs $TimeoutMs
}

function Test-DeviceOnline {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial
    )

    $res = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('get-state') -TimeoutMs 15000
    $state = $res.StdOut.Trim()
    $online = ($res.ExitCode -eq 0 -and $state -eq 'device')
    $msg = if ($online) {
        "Device '$DeviceSerial' is online (state=device)."
    }
    else {
        $detail = ($res.StdErr + ' ' + $res.StdOut).Trim()
        if ([string]::IsNullOrWhiteSpace($detail)) { $detail = "ExitCode=$($res.ExitCode), State='$state'" }
        "Device '$DeviceSerial' is NOT online: $detail"
    }

    return [pscustomobject]@{
        Online    = $online
        State     = $state
        Message   = $msg
        RawResult = $res
    }
}

function Assert-DeviceOnline {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial
    )

    $status = Test-DeviceOnline -AdbPath $AdbPath -DeviceSerial $DeviceSerial
    if (-not $status.Online) {
        throw $status.Message
    }
    return $status.State
}

function Clear-Logcat {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial
    )

    return Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('logcat', '-c') -TimeoutMs 15000
}

function Test-LogcatClean {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial,

        [Parameter(Mandatory = $true)]
        [string]$PackageName,

        [string]$SavePath = '',

        [switch]$ClearAfter
    )

    $res = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('logcat', '-d', '-v', 'time', '*:E', 'AndroidRuntime:E') -TimeoutMs 30000
    $raw = $res.StdOut
    if (-not [string]::IsNullOrWhiteSpace($SavePath)) {
        $dir = Split-Path -Parent $SavePath
        if (-not [string]::IsNullOrWhiteSpace($dir) -and -not (Test-Path -LiteralPath $dir -PathType Container)) {
            [void](New-Item -ItemType Directory -Path $dir -Force)
        }
        $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
        [System.IO.File]::WriteAllText($SavePath, $raw, $utf8NoBom)
    }

    if ($ClearAfter) {
        [void](Clear-Logcat -AdbPath $AdbPath -DeviceSerial $DeviceSerial)
    }

    $lines = @()
    if (-not [string]::IsNullOrWhiteSpace($raw)) {
        $lines = @($raw -split "`r?`n")
    }

    # Best-effort target PID resolution so native/ART/GL lines can be correlated by PID
    $targetPids = New-Object System.Collections.Generic.List[string]
    $pidRes = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', 'pidof', $PackageName) -TimeoutMs 8000
    if ($pidRes.ExitCode -eq 0 -and -not [string]::IsNullOrWhiteSpace($pidRes.StdOut)) {
        foreach ($tok in ($pidRes.StdOut.Trim() -split '\s+')) {
            if ($tok -match '^\d+$') {
                $targetPids.Add($tok)
            }
        }
    }

    $fatalMatches = New-Object System.Collections.Generic.List[string]
    $warningMatches = New-Object System.Collections.Generic.List[string]
    $pkgEscaped = [regex]::Escape($PackageName)

    # Parse AndroidRuntime / FATAL EXCEPTION blocks so third-party crashes are logged as warnings
    $inBlock = $false
    $blockLines = New-Object System.Collections.Generic.List[string]
    $blockProcessPkg = ''
    $blockHasOom = $false

    $flushBlock = {
        param(
            [System.Collections.Generic.List[string]]$blk,
            [string]$procPkg,
            [bool]$hasOom
        )
        if ($blk.Count -eq 0) { return }
        $isOtherPkg = (-not [string]::IsNullOrWhiteSpace($procPkg)) -and ($procPkg -ne $PackageName)
        if ($isOtherPkg) {
            $warningMatches.Add(("Third-party crash ignored ($procPkg): " + $blk[0]))
            return
        }
        foreach ($bl in $blk) {
            if ($bl -match 'FATAL EXCEPTION|AndroidRuntime|OutOfMemoryError|UncaughtException' -or $bl -match $pkgEscaped) {
                $fatalMatches.Add($bl)
            }
        }
        if ($fatalMatches.Count -eq 0 -and $hasOom) {
            $fatalMatches.Add($blk[0])
        }
    }

    foreach ($line in $lines) {
        $isTimestampedNonRuntime = ($line -match '^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}') -and ($line -notmatch 'AndroidRuntime')
        if ($inBlock -and ($isTimestampedNonRuntime -or $line -match 'FATAL EXCEPTION')) {
            & $flushBlock $blockLines $blockProcessPkg $blockHasOom
            $blockLines.Clear()
            $blockProcessPkg = ''
            $blockHasOom = $false
            $inBlock = $false
        }

        if ($line -match 'FATAL EXCEPTION' -or ($line -match 'AndroidRuntime' -and $line -match "Process:\s*$pkgEscaped|FATAL|Exception|Error|OutOfMemoryError")) {
            $inBlock = $true
            $blockLines.Add($line)
            if ($line -match 'Process:\s*([^\s,]+)') {
                $blockProcessPkg = $Matches[1]
            }
            if ($line -match 'OutOfMemoryError') {
                $blockHasOom = $true
            }
            continue
        }

        if ($inBlock) {
            $blockLines.Add($line)
            if ($line -match 'Process:\s*([^\s,]+)') {
                $blockProcessPkg = $Matches[1]
            }
            if ($line -match 'OutOfMemoryError') {
                $blockHasOom = $true
            }
            continue
        }

        # Flag OutOfMemoryError regardless of whether $PackageName appears on the same line
        if ($line -match 'OutOfMemoryError') {
            $fatalMatches.Add($line)
            continue
        }

        $matchesTargetPid = $false
        if ($targetPids.Count -gt 0 -and $line -match '^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d+\s+\S+\s+(\d+)\s+') {
            if ($targetPids -contains $Matches[1]) {
                $matchesTargetPid = $true
            }
        }

        if (($line -match $pkgEscaped -or $matchesTargetPid) -and $line -match 'OutOfMemoryError|Fatal signal|SIGABRT|SIGSEGV|GL_INVALID|EGL_BAD') {
            $fatalMatches.Add($line)
        }
    }

    if ($inBlock) {
        & $flushBlock $blockLines $blockProcessPkg $blockHasOom
    }

    $uniqueWarnings = @($warningMatches | Select-Object -Unique)
    foreach ($w in $uniqueWarnings) {
        Write-Warning $w
    }

    $uniqueMatches = @($fatalMatches | Select-Object -Unique)
    $clean = ($res.ExitCode -eq 0 -and $uniqueMatches.Count -eq 0)
    $warnNote = if ($uniqueWarnings.Count -gt 0) { " (Ignored $($uniqueWarnings.Count) unrelated third-party crash warning(s).)" } else { '' }
    $summary = if ($res.ExitCode -ne 0) {
        "logcat command failed (ExitCode=$($res.ExitCode)): $($res.StdErr.Trim())"
    }
    elseif ($uniqueMatches.Count -eq 0) {
        "0 fatal/crash entries detected for $PackageName.$warnNote"
    }
    else {
        "Detected $($uniqueMatches.Count) fatal/error logcat line(s): $($uniqueMatches[0])$warnNote"
    }

    return [pscustomobject]@{
        Clean        = $clean
        FatalCount   = $uniqueMatches.Count
        ErrorLines   = $uniqueMatches
        WarningLines = $uniqueWarnings
        RawOutput    = $raw
        Summary      = $summary
        ExitCode     = $res.ExitCode
    }
}

function Get-AppMemInfoPssKb {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial,

        [Parameter(Mandatory = $true)]
        [string]$PackageName
    )

    $res = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', 'dumpsys', 'meminfo', $PackageName) -TimeoutMs 20000
    $out = $res.StdOut
    $found = $false
    $pssKb = 0

    if ($res.ExitCode -eq 0 -and -not [string]::IsNullOrWhiteSpace($out)) {
        if ($out -match 'TOTAL\s+PSS:\s*(\d+)') {
            $pssKb = [int]$Matches[1]
            $found = $true
        }
        elseif ($out -match '(?m)^\s*TOTAL\s+(\d+)\s+\d+') {
            $pssKb = [int]$Matches[1]
            $found = $true
        }
    }

    return [pscustomobject]@{
        Found      = $found
        TotalPssKb = $pssKb
        RawOutput  = $out
        Error      = $res.StdErr.Trim()
        ExitCode   = $res.ExitCode
    }
}

function Save-DeviceScreenshot {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial,

        [Parameter(Mandatory = $true)]
        [string]$LocalPath
    )

    $dir = Split-Path -Parent $LocalPath
    if (-not [string]::IsNullOrWhiteSpace($dir) -and -not (Test-Path -LiteralPath $dir -PathType Container)) {
        [void](New-Item -ItemType Directory -Path $dir -Force)
    }

    $remotePath = '/data/local/tmp/vyora_cap_' + ([guid]::NewGuid().ToString('N')) + '.png'
    try {
        $capRes = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', 'screencap', '-p', $remotePath) -TimeoutMs 20000
        if ($capRes.ExitCode -ne 0) {
            return [pscustomobject]@{
                Success   = $false
                LocalPath = $LocalPath
                SizeBytes = 0
                Error     = "screencap failed: $($capRes.StdErr) $($capRes.StdOut)".Trim()
            }
        }

        $pullRes = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('pull', $remotePath, $LocalPath) -TimeoutMs 20000
        if ($pullRes.ExitCode -ne 0 -or -not (Test-Path -LiteralPath $LocalPath -PathType Leaf)) {
            return [pscustomobject]@{
                Success   = $false
                LocalPath = $LocalPath
                SizeBytes = 0
                Error     = "adb pull failed: $($pullRes.StdErr) $($pullRes.StdOut)".Trim()
            }
        }

        $len = (Get-Item -LiteralPath $LocalPath).Length
        return [pscustomobject]@{
            Success   = ($len -gt 0)
            LocalPath = $LocalPath
            SizeBytes = [int64]$len
            Error     = if ($len -gt 0) { '' } else { 'Pulled screenshot file was 0 bytes.' }
        }
    }
    finally {
        [void](Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', 'rm', '-f', $remotePath) -TimeoutMs 10000)
    }
}

function Get-UiDumpXml {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial
    )

    $id = [guid]::NewGuid().ToString('N')
    $remoteXml = "/data/local/tmp/vyora_uidump_$id.xml"
    $localXml = Join-Path $env:TEMP "vyora_uidump_$id.xml"

    try {
        $dumpRes = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', 'uiautomator', 'dump', $remoteXml) -TimeoutMs 20000
        if ($dumpRes.ExitCode -ne 0) {
            return [pscustomobject]@{
                Success = $false
                Xml     = $null
                RawXml  = ''
                Error   = "uiautomator dump failed: $($dumpRes.StdErr) $($dumpRes.StdOut)".Trim()
            }
        }

        $pullRes = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('pull', $remoteXml, $localXml) -TimeoutMs 15000
        if ($pullRes.ExitCode -ne 0 -or -not (Test-Path -LiteralPath $localXml -PathType Leaf)) {
            return [pscustomobject]@{
                Success = $false
                Xml     = $null
                RawXml  = ''
                Error   = "uiautomator XML pull failed: $($pullRes.StdErr) $($pullRes.StdOut)".Trim()
            }
        }

        $raw = [System.IO.File]::ReadAllText($localXml, [System.Text.Encoding]::UTF8)
        [xml]$parsed = $raw
        return [pscustomobject]@{
            Success = $true
            Xml     = $parsed
            RawXml  = $raw
            Error   = ''
        }
    }
    catch {
        return [pscustomobject]@{
            Success = $false
            Xml     = $null
            RawXml  = ''
            Error   = $_.Exception.Message
        }
    }
    finally {
        [void](Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', 'rm', '-f', $remoteXml) -TimeoutMs 10000)
        if (Test-Path -LiteralPath $localXml -PathType Leaf) {
            Remove-Item -LiteralPath $localXml -Force -ErrorAction SilentlyContinue
        }
    }
}

function Invoke-UiTapByMatch {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial,

        [Parameter(Mandatory = $true)]
        [string]$Pattern,

        [xml]$UiXml = $null
    )

    $xmlDoc = $UiXml
    if ($null -eq $xmlDoc) {
        $dump = Get-UiDumpXml -AdbPath $AdbPath -DeviceSerial $DeviceSerial
        if (-not $dump.Success) {
            return [pscustomobject]@{
                Tapped      = $false
                X           = 0
                Y           = 0
                MatchedText = ''
                MatchedDesc = ''
                Error       = $dump.Error
            }
        }
        $xmlDoc = $dump.Xml
    }

    $nodes = $xmlDoc.SelectNodes('//node')
    if ($null -eq $nodes) {
        return [pscustomobject]@{
            Tapped      = $false
            X           = 0
            Y           = 0
            MatchedText = ''
            MatchedDesc = ''
            Error       = "No UI nodes found for pattern '$Pattern'."
        }
    }

    foreach ($node in $nodes) {
        $textAttr = $node.GetAttribute('text')
        $descAttr = $node.GetAttribute('content-desc')
        $boundsAttr = $node.GetAttribute('bounds')

        $isMatch = ($textAttr -match $Pattern) -or ($descAttr -match $Pattern)
        if ($isMatch -and $boundsAttr -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
            $left = [int]$Matches[1]
            $top = [int]$Matches[2]
            $right = [int]$Matches[3]
            $bottom = [int]$Matches[4]
            if (($right -gt $left) -and ($bottom -gt $top)) {
                $x = [int](($left + $right) / 2)
                $y = [int](($top + $bottom) / 2)
                $tapRes = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', 'input', 'tap', [string]$x, [string]$y) -TimeoutMs 10000
                return [pscustomobject]@{
                    Tapped      = ($tapRes.ExitCode -eq 0)
                    X           = $x
                    Y           = $y
                    MatchedText = $textAttr
                    MatchedDesc = $descAttr
                    Error       = if ($tapRes.ExitCode -eq 0) { '' } else { $tapRes.StdErr.Trim() }
                }
            }
        }
    }

    return [pscustomobject]@{
        Tapped      = $false
        X           = 0
        Y           = 0
        MatchedText = ''
        MatchedDesc = ''
        Error       = "No UI node matched pattern '$Pattern'."
    }
}

function Get-RunAsSqliteDb {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$AdbPath,

        [Parameter(Mandatory = $true)]
        [string]$DeviceSerial,

        [Parameter(Mandatory = $true)]
        [string]$PackageName,

        [string]$RemoteRelativePath = 'databases/prism_studio.db',

        [string]$LocalPath = ''
    )

    if ([string]::IsNullOrWhiteSpace($LocalPath)) {
        $LocalPath = Join-Path $env:TEMP ('vyora_db_' + [guid]::NewGuid().ToString('N') + '.db')
    }

    $dir = Split-Path -Parent $LocalPath
    if (-not [string]::IsNullOrWhiteSpace($dir) -and -not (Test-Path -LiteralPath $dir -PathType Container)) {
        [void](New-Item -ItemType Directory -Path $dir -Force)
    }

    $res = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', "run-as $PackageName base64 $RemoteRelativePath") -TimeoutMs 30000
    if ($res.ExitCode -ne 0) {
        return [pscustomobject]@{
            Success   = $false
            LocalPath = $LocalPath
            SizeBytes = 0
            Error     = "run-as base64 failed: $($res.StdErr) $($res.StdOut)".Trim()
        }
    }

    $b64 = ($res.StdOut -replace '\s+', '')
    if ([string]::IsNullOrWhiteSpace($b64) -or $b64 -match 'No such file|not debuggable|Permission denied') {
        return [pscustomobject]@{
            Success   = $false
            LocalPath = $LocalPath
            SizeBytes = 0
            Error     = "Unable to extract '$RemoteRelativePath' via run-as: $($res.StdOut.Trim())"
        }
    }

    try {
        $bytes = [System.Convert]::FromBase64String($b64)
        [System.IO.File]::WriteAllBytes($LocalPath, $bytes)

        # Also extract -wal and -shm if present so SQLite sees latest committed WAL pages
        foreach ($suffix in @('-wal', '-shm')) {
            $sidecarRes = Invoke-Adb -AdbPath $AdbPath -DeviceSerial $DeviceSerial -Arguments @('shell', "run-as $PackageName base64 $RemoteRelativePath$suffix") -TimeoutMs 15000
            if ($sidecarRes.ExitCode -eq 0 -and -not [string]::IsNullOrWhiteSpace($sidecarRes.StdOut) -and $sidecarRes.StdOut -notmatch 'No such file') {
                $sideB64 = ($sidecarRes.StdOut -replace '\s+', '')
                if (-not [string]::IsNullOrWhiteSpace($sideB64)) {
                    try {
                        $sideBytes = [System.Convert]::FromBase64String($sideB64)
                        [System.IO.File]::WriteAllBytes(($LocalPath + $suffix), $sideBytes)
                    }
                    catch {}
                }
            }
        }

        return [pscustomobject]@{
            Success   = $true
            LocalPath = $LocalPath
            SizeBytes = $bytes.Length
            Error     = ''
        }
    }
    catch {
        return [pscustomobject]@{
            Success   = $false
            LocalPath = $LocalPath
            SizeBytes = 0
            Error     = "Base64 decode failed: $($_.Exception.Message)"
        }
    }
}

function New-VerifyResult {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$Suite,

        [Parameter(Mandatory = $true)]
        [string]$Id,

        [Parameter(Mandatory = $true)]
        [string]$Name,

        [Parameter(Mandatory = $true)]
        [ValidateSet('PASS', 'FAIL', 'SKIPPED', 'DRY_RUN', 'WARN')]
        [string]$Status,

        [string]$Message = '',

        [int]$DurationMs = 0,

        [string]$EvidencePath = ''
    )

    return [pscustomobject]@{
        Suite        = $Suite
        Id           = $Id
        Name         = $Name
        Status       = $Status
        Message      = $Message
        DurationMs   = $DurationMs
        EvidencePath = $EvidencePath
        TimestampUtc = [DateTime]::UtcNow.ToString('o')
    }
}

function Write-VerifyReport {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory = $true)]
        [string]$ReportDir,

        [Parameter(Mandatory = $true)]
        [string]$SuiteName,

        [Parameter(Mandatory = $true)]
        [AllowEmptyCollection()]
        [object[]]$Results,

        [string]$DeviceSerial = 'RZCYA0YRWDN',

        [string]$PackageName = 'com.prismstudio.personalization',

        [string]$Mode = 'LIVE',

        [string]$FilePrefix = 's24-verify-report',

        [string]$LogcatSummary = ''
    )

    $resolvedDir = Resolve-ReportDirPath -ReportDir $ReportDir
    $stamp = [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss')
    $jsonPath = Join-Path $resolvedDir "$FilePrefix-$stamp.json"
    $mdPath = Join-Path $resolvedDir "$FilePrefix-$stamp.md"

    $arr = @($Results)
    $passCount = @($arr | Where-Object { $_.Status -eq 'PASS' }).Count
    $failCount = @($arr | Where-Object { $_.Status -eq 'FAIL' }).Count
    $skipCount = @($arr | Where-Object { $_.Status -eq 'SKIPPED' }).Count
    $dryCount = @($arr | Where-Object { $_.Status -eq 'DRY_RUN' }).Count
    $warnCount = @($arr | Where-Object { $_.Status -eq 'WARN' }).Count

    $overallStatus = if ($failCount -gt 0) {
        'FAIL'
    }
    elseif ($Mode -eq 'DRY_RUN') {
        'DRY_RUN'
    }
    elseif ($Mode -eq 'SKIP_DEVICE' -and $passCount -eq 0 -and $skipCount -gt 0) {
        'SKIPPED'
    }
    elseif ($passCount -gt 0) {
        'PASS'
    }
    else {
        'SKIPPED'
    }

    $reportObj = [ordered]@{
        schemaVersion = 1
        suiteName     = $SuiteName
        generatedUtc  = [DateTime]::UtcNow.ToString('o')
        mode          = $Mode
        overallStatus = $overallStatus
        deviceSerial  = $DeviceSerial
        packageName   = $PackageName
        host          = [ordered]@{
            machineName       = $env:COMPUTERNAME
            powerShellVersion = $PSVersionTable.PSVersion.ToString()
            javaHome          = $env:JAVA_HOME
            androidHome       = $env:ANDROID_HOME
        }
        summary       = [ordered]@{
            total   = $arr.Count
            pass    = $passCount
            fail    = $failCount
            skipped = $skipCount
            dryRun  = $dryCount
            warn    = $warnCount
        }
        logcatSummary = $LogcatSummary
        results       = $arr
    }

    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    $jsonText = $reportObj | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($jsonPath, $jsonText, $utf8NoBom)

    $sb = New-Object System.Text.StringBuilder
    [void]$sb.AppendLine("# Galaxy S24 Verification Report — $SuiteName")
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine("- **Generated (UTC):** $($reportObj.generatedUtc)")
    [void]$sb.AppendLine("- **Mode:** ``$Mode``")
    [void]$sb.AppendLine("- **Overall Status:** **$overallStatus**")
    [void]$sb.AppendLine("- **Device Serial:** ``$DeviceSerial``")
    [void]$sb.AppendLine("- **Package Name:** ``$PackageName``")
    [void]$sb.AppendLine("- **PowerShell Version:** ``$($reportObj.host.powerShellVersion)``")
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine('## Summary')
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine('| Total | PASS | FAIL | SKIPPED | DRY_RUN | WARN |')
    [void]$sb.AppendLine('|------:|-----:|-----:|--------:|--------:|-----:|')
    [void]$sb.AppendLine("| $($arr.Count) | $passCount | $failCount | $skipCount | $dryCount | $warnCount |")
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine('## Check Results')
    [void]$sb.AppendLine('')
    [void]$sb.AppendLine('| Suite | ID | Check | Status | Duration (ms) | Message | Evidence |')
    [void]$sb.AppendLine('|-------|----|-------|--------|--------------:|---------|----------|')
    foreach ($r in $arr) {
        $safeMsg = ([string]$r.Message -replace '\|', '\|' -replace "`r?`n", ' ')
        $safeEv = ([string]$r.EvidencePath -replace '\|', '\|')
        [void]$sb.AppendLine("| $($r.Suite) | $($r.Id) | $($r.Name) | **$($r.Status)** | $($r.DurationMs) | $safeMsg | $safeEv |")
    }
    if (-not [string]::IsNullOrWhiteSpace($LogcatSummary)) {
        [void]$sb.AppendLine('')
        [void]$sb.AppendLine('## Logcat Summary')
        [void]$sb.AppendLine('')
        [void]$sb.AppendLine('```text')
        [void]$sb.AppendLine($LogcatSummary)
        [void]$sb.AppendLine('```')
    }

    [System.IO.File]::WriteAllText($mdPath, $sb.ToString(), $utf8NoBom)

    return [pscustomobject]@{
        JsonPath      = $jsonPath
        MarkdownPath  = $mdPath
        OverallStatus = $overallStatus
        Summary       = $reportObj.summary
    }
}

Export-ModuleMember -Function @(
    'ConvertTo-QuotedArgumentString',
    'Invoke-ExternalTool',
    'Resolve-AdbPath',
    'Resolve-ScrcpyPath',
    'Resolve-JavaPath',
    'Resolve-ApkPath',
    'Resolve-ReportDirPath',
    'Invoke-Adb',
    'Invoke-Scrcpy',
    'Test-DeviceOnline',
    'Assert-DeviceOnline',
    'Clear-Logcat',
    'Test-LogcatClean',
    'Get-AppMemInfoPssKb',
    'Save-DeviceScreenshot',
    'Get-UiDumpXml',
    'Invoke-UiTapByMatch',
    'Get-RunAsSqliteDb',
    'New-VerifyResult',
    'Write-VerifyReport'
)
