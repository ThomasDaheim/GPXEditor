<#
.SYNOPSIS
    Measures the startup of GPXEditor (plan 3a, K2).

.DESCRIPTION
    Starts build\install\GPXEditor\bin\GPXEditor.bat several times with its own preferences node
    (tf/gpx/edit/timing) and -Dgpxeditor.startupTiming=true. GPXEditor writes
    "STARTUP window <ms>" (main window usable) and "STARTUP map <ms>" (map loaded), both in millis
    since the start of the JVM, and ends itself after "map". The script prints all values and the
    median per measuring point. Map tiles come from the network - hence the median.

    Run "gradlew installDist" before.

.PARAMETER Runs
    Number of starts (default 5).

.PARAMETER TimeoutSeconds
    Maximum time per start (default 120).

.PARAMETER MapCenter
    Center of the map as "lat lon" (default "47.0 11.0") - given as -mapCenter, so that GPXEditor doesn't ask a public
    IP service for the location before its window opens (its answer time and rate limit would be measured as well).

.PARAMETER Bat
    Start script to measure (default build\install\GPXEditor\bin\GPXEditor.bat of this repo) - e.g. of an older
    version built in another folder, to compare.
#>
param(
    [int] $Runs = 5,
    [int] $TimeoutSeconds = 120,
    [string] $MapCenter = '47.0 11.0',
    [string] $Bat = ''
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$bat = if ($Bat) { $Bat } else { Join-Path $root 'build\install\GPXEditor\bin\GPXEditor.bat' }
if (-not (Test-Path $bat)) {
    throw "$bat not found - run 'gradlew installDist' first"
}

$values = @{ 'window' = @(); 'map' = @() }
$oldJavaOpts = $env:JAVA_OPTS
$env:JAVA_OPTS = '-Dgpxeditor.preferences=tf/gpx/edit/timing -Dgpxeditor.startupTiming=true -Dgpxeditor.startupTiming.exit=true'
try {
    for ($run = 1; $run -le $Runs; $run++) {
        $out = [System.IO.Path]::GetTempFileName()
        $process = Start-Process -FilePath $bat -ArgumentList @('-mapCenter', "`"$MapCenter`"") -RedirectStandardOutput $out -NoNewWindow -PassThru
        if (-not $process.WaitForExit($TimeoutSeconds * 1000)) {
            # end the whole process tree of the batch file (java.exe below cmd.exe)
            & taskkill.exe /T /F /PID $process.Id | Out-Null
            Write-Warning "run $run - no result within $TimeoutSeconds s"
        }
        $line = "run ${run}:"
        foreach ($match in (Select-String -Path $out -Pattern '^STARTUP (\w+) (\d+)$')) {
            $what = $match.Matches[0].Groups[1].Value
            $millis = [int] $match.Matches[0].Groups[2].Value
            if ($values.ContainsKey($what)) {
                $values[$what] += $millis
            }
            $line += " $what=$millis"
        }
        Write-Output $line
        Remove-Item $out
    }
} finally {
    $env:JAVA_OPTS = $oldJavaOpts
}

foreach ($what in 'window', 'map') {
    $sorted = @($values[$what] | Sort-Object)
    if ($sorted.Count -eq 0) {
        Write-Output "$what - no values"
        continue
    }
    $middle = [int][Math]::Floor($sorted.Count / 2)
    if ($sorted.Count % 2 -eq 1) {
        $median = $sorted[$middle]
    } else {
        $median = ($sorted[$middle - 1] + $sorted[$middle]) / 2
    }
    Write-Output ("{0}: median {1} ms (values {2})" -f $what, $median, ($values[$what] -join ', '))
}
