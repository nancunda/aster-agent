param(
    [string]$RepoRoot = (Get-Location).Path,
    [Parameter(Mandatory = $true)]
    [string]$WorktreePath,
    [string]$Task = ":app:assembleDebug",
    [int]$MaxWorkers = 2
)

$javaHome = $env:JAVA_HOME
$androidHome = $env:ANDROID_HOME

if (-not $javaHome) {
    throw "JAVA_HOME is not set."
}

$worktree = (Resolve-Path $WorktreePath).Path
$arguments = @("--console=plain", "--max-workers=$MaxWorkers", $Task)

$jobMain = Start-Job -ScriptBlock {
    param($path, $gradleArgs, $jdk, $sdk)
    $env:JAVA_HOME = $jdk
    $env:ANDROID_HOME = $sdk
    Set-Location $path
    & .\gradlew.bat @gradleArgs
    exit $LASTEXITCODE
} -ArgumentList $RepoRoot, $arguments, $javaHome, $androidHome

$jobWorktree = Start-Job -ScriptBlock {
    param($path, $gradleArgs, $jdk, $sdk)
    $env:JAVA_HOME = $jdk
    $env:ANDROID_HOME = $sdk
    Set-Location $path
    & .\gradlew.bat @gradleArgs
    exit $LASTEXITCODE
} -ArgumentList $worktree, $arguments, $javaHome, $androidHome

$peakBytes = 0
$watch = [System.Diagnostics.Stopwatch]::StartNew()

while (($jobMain.State -eq "Running") -or ($jobWorktree.State -eq "Running")) {
    $java = Get-Process java -ErrorAction SilentlyContinue
    if ($java) {
        $current = ($java | Measure-Object WorkingSet64 -Sum).Sum
        if ($current -gt $peakBytes) {
            $peakBytes = $current
        }
    }
    Start-Sleep -Seconds 2
}

$watch.Stop()
Wait-Job $jobMain, $jobWorktree | Out-Null

$outMain = Receive-Job $jobMain
$outWorktree = Receive-Job $jobWorktree
$stateMain = $jobMain.State
$stateWorktree = $jobWorktree.State

Remove-Job $jobMain, $jobWorktree -Force

[pscustomobject]@{
    RepoRoot        = $RepoRoot
    Worktree        = $worktree
    Task            = $Task
    MaxWorkers      = $MaxWorkers
    ElapsedSeconds  = [math]::Round($watch.Elapsed.TotalSeconds, 1)
    PeakJavaMB      = [math]::Round($peakBytes / 1MB, 0)
    MainState       = $stateMain
    WorktreeState   = $stateWorktree
    MainTail        = ($outMain | Select-Object -Last 5) -join "`n"
    WorktreeTail    = ($outWorktree | Select-Object -Last 5) -join "`n"
} | Format-List
