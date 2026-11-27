param(
    [string]$RepoRoot = (Get-Location).Path,
    [int]$MaxWorkers = 2
)

$ErrorActionPreference = "Stop"
$reportDir = Join-Path $RepoRoot "build\gate-reports"
New-Item -ItemType Directory -Force -Path $reportDir | Out-Null

$javaHome = $env:JAVA_HOME
$androidHome = $env:ANDROID_HOME

if (-not $javaHome) {
    throw "JAVA_HOME is not set."
}

$steps = @(
    @{
        Name = "waivers"
        Kind = "powershell"
        Args = @(
            "-NoProfile",
            "-ExecutionPolicy", "Bypass",
            "-File", (Join-Path $RepoRoot "tools\dev\check-waivers.ps1")
        )
    },
    @{
        Name = "check"
        Kind = "gradle"
        Args = @("check", "--max-workers=$MaxWorkers", "--console=plain")
    },
    @{
        Name = "buildHealth"
        Kind = "gradle"
        Args = @("buildHealth", "--max-workers=$MaxWorkers", "--console=plain")
    },
    @{
        Name = "apiCheck"
        Kind = "gradle"
        Args = @(":core:contract:apiCheck", "--console=plain")
    },
    @{
        Name = "moduleGraph"
        Kind = "gradle"
        Args = @(":app:assertModuleGraph", "--console=plain")
    }
)

$results = @()
$failed = $false

foreach ($step in $steps) {
    $logPath = Join-Path $reportDir "$($step.Name).log"
    $started = Get-Date
    Write-Host "`n=== $($step.Name) ===" -ForegroundColor Cyan

    Push-Location $RepoRoot
    try {
        if ($step.Kind -eq "gradle") {
            $env:JAVA_HOME = $javaHome
            $env:ANDROID_HOME = $androidHome
            & .\gradlew.bat @($step.Args) 2>&1 | Tee-Object -FilePath $logPath
        }
        else {
            & powershell @($step.Args) 2>&1 | Tee-Object -FilePath $logPath
        }
        $exitCode = $LASTEXITCODE
    }
    catch {
        $_ | Out-String | Tee-Object -FilePath $logPath -Append
        $exitCode = 1
    }
    finally {
        Pop-Location
    }

    $duration = [math]::Round(((Get-Date) - $started).TotalSeconds, 1)
    $status = if ($exitCode -eq 0) { "PASS" } else { "FAIL" }
    if ($exitCode -ne 0) { $failed = $true }

    $results += [pscustomobject]@{
        name     = $step.Name
        status   = $status
        exitCode = $exitCode
        seconds  = $duration
        log      = $logPath
    }

    Write-Host "$($step.Name): $status (${duration}s)" -ForegroundColor $(if ($exitCode -eq 0) { "Green" } else { "Red" })
}

$summary = [pscustomobject]@{
    timestamp = (Get-Date).ToString("o")
    repoRoot  = $RepoRoot
    javaHome  = $javaHome
    results   = $results
}

$jsonPath = Join-Path $reportDir "summary.json"
$mdPath = Join-Path $reportDir "summary.md"
$summary | ConvertTo-Json -Depth 6 | Set-Content -Path $jsonPath -Encoding utf8

$md = @("# Gate Report", "", "- Time: $($summary.timestamp)", "- Repo: $RepoRoot", "", "| Step | Status | Seconds |", "|---|---|---|")
foreach ($result in $results) {
    $md += "| $($result.name) | $($result.status) | $($result.seconds) |"
}
$md += ""
$md += "Logs: ``$reportDir``"
$md | Set-Content -Path $mdPath -Encoding utf8

Write-Host "`nSummary: $mdPath" -ForegroundColor Cyan
if ($failed) { exit 1 }
