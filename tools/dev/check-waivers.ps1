param(
    [string]$Path = (Join-Path $PSScriptRoot "..\..\architecture\waivers.json")
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path $Path)) {
    Write-Error "Waiver file not found: $Path"
    exit 1
}

$raw = Get-Content $Path -Raw
if ([string]::IsNullOrWhiteSpace($raw)) {
    $raw = "[]"
}

$parsed = $raw | ConvertFrom-Json
$waivers = @($parsed | Where-Object { $null -ne $_ })
$required = @("id", "rule", "path", "owner", "reason", "ticket", "expires", "approved_by")
$today = (Get-Date).Date
$errors = New-Object System.Collections.Generic.List[string]
$seenIds = @{}

foreach ($waiver in $waivers) {
    foreach ($field in $required) {
        $value = $waiver.$field
        if ([string]::IsNullOrWhiteSpace([string]$value)) {
            $errors.Add("waiver $($waiver.id): missing field '$field'")
        }
    }

    if ($waiver.id) {
        if ($seenIds.ContainsKey($waiver.id)) {
            $errors.Add("duplicate waiver id: $($waiver.id)")
        }
        $seenIds[$waiver.id] = $true
    }

    if ($waiver.expires) {
        try {
            $expires = [datetime]::Parse($waiver.expires)
            if ($expires.Date -lt $today) {
                $errors.Add("waiver $($waiver.id): expired on $($expires.ToString('yyyy-MM-dd'))")
            }
        }
        catch {
            $errors.Add("waiver $($waiver.id): invalid expires '$($waiver.expires)'")
        }
    }
}

if ($errors.Count -gt 0) {
    $errors | ForEach-Object { Write-Host "ERROR: $_" -ForegroundColor Red }
    exit 1
}

Write-Host "OK: $($waivers.Count) waiver(s) valid" -ForegroundColor Green
if ($waivers.Count -gt 0) {
    $waivers |
        Select-Object id, rule, path, owner, expires, approved_by |
        Format-Table -AutoSize
}
