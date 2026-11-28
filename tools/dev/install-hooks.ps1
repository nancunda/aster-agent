[CmdletBinding()]
param(
    [string]$RepoRoot
)

$ErrorActionPreference = "Stop"

if (-not $RepoRoot) {
    $RepoRoot = git -C $PSScriptRoot rev-parse --show-toplevel 2>$null
}
if (-not $RepoRoot) {
    throw "Cannot locate the Git repository. Run inside the repo or pass -RepoRoot."
}

Push-Location $RepoRoot
try {
    $inside = git rev-parse --is-inside-work-tree 2>$null
    if ($LASTEXITCODE -ne 0 -or $inside -ne "true") {
        throw "$RepoRoot is not a Git working tree."
    }

    git config core.hooksPath .githooks
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to set core.hooksPath."
    }

    $hooks = @("pre-commit", "commit-msg", "pre-push")
    foreach ($hook in $hooks) {
        $relative = ".githooks/$hook"
        $absolute = Join-Path $RepoRoot $relative
        if (-not (Test-Path -LiteralPath $absolute -PathType Leaf)) {
            throw "Missing hook file: $relative"
        }

        $tracked = git ls-files -- $relative
        if ($tracked) {
            git update-index --chmod=+x -- $relative
            if ($LASTEXITCODE -ne 0) {
                throw "Failed to set executable bit: $relative"
            }
            Write-Host "Executable bit set: $relative"
        }
        else {
            Write-Warning "$relative is not tracked yet; add it with git add --chmod=+x."
        }
    }

    Write-Host ""
    Write-Host "core.hooksPath = $(git config --get core.hooksPath)"
    Write-Host "Installed: pre-commit / commit-msg / pre-push"
    Write-Host "Skip pre-push temporarily: `$env:SKIP_GRADLE_HOOK='1'; git push"
}
finally {
    Pop-Location
}
