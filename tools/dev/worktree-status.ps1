param(
    [string]$RepoRoot = (Get-Location).Path
)

Push-Location $RepoRoot
try {
    $records = @()
    $current = @{}

    foreach ($line in (git worktree list --porcelain)) {
        if ([string]::IsNullOrWhiteSpace($line)) {
            if ($current.Count -gt 0) {
                $records += [pscustomobject]$current
                $current = @{}
            }
            continue
        }

        $parts = $line -split ' ', 2
        $key = $parts[0]
        $value = if ($parts.Count -gt 1) { $parts[1] } else { $true }
        $current[$key] = $value
    }

    if ($current.Count -gt 0) {
        $records += [pscustomobject]$current
    }

    $rows = foreach ($record in $records) {
        $path = $record.worktree
        $branch = if ($record.branch) { $record.branch -replace '^refs/heads/', '' } else { '(detached)' }
        $head = if ($record.HEAD) { $record.HEAD.Substring(0, [Math]::Min(8, $record.HEAD.Length)) } else { '' }

        $dirty = ''
        $aheadBehind = ''
        if (Test-Path $path) {
            $status = git -C $path status --porcelain 2>$null
            $dirty = if ($status) { "dirty:$($status.Count)" } else { 'clean' }

            $counts = git -C $path rev-list --left-right --count 'HEAD...@{upstream}' 2>$null
            if ($LASTEXITCODE -eq 0 -and $counts) {
                $aheadBehind = $counts.Trim()
            }
        }
        else {
            $dirty = 'missing'
        }

        [pscustomobject]@{
            Path        = $path
            Branch      = $branch
            Head        = $head
            Dirty       = $dirty
            AheadBehind = $aheadBehind
            Locked      = [bool]$record.locked
            Prunable    = [bool]$record.prunable
        }
    }

    $rows | Format-Table -AutoSize
}
finally {
    Pop-Location
}
