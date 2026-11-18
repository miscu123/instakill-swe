# Runs the Locust experiments headless for a set of user counts and stores
# Locust CSV stats + resource samples under loadtest/results/<label>/.
#
# Usage (backend must already be running on $HostUrl):
#   ./loadtest/run_experiments.ps1 -Label sqlite
#   ./loadtest/run_experiments.ps1 -Label postgres -Users 1,2,5,10,25,50
param(
    [Parameter(Mandatory = $true)][string]$Label,
    [int[]]$Users = @(1, 2, 5, 10, 25, 50),
    [int]$RunTimeSec = 60,
    [string]$HostUrl = "http://localhost:8081",
    # Optional script run before each experiment (e.g. to reset the database)
    [string]$ResetCommand = ""
)

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$outDir = Join-Path $PSScriptRoot "results\$Label"
New-Item -ItemType Directory -Force $outDir | Out-Null

foreach ($u in $Users) {
    if ($ResetCommand) {
        Write-Host "[$Label] resetting database: $ResetCommand"
        Invoke-Expression $ResetCommand
    }
    $spawnRate = [math]::Max(1, [math]::Ceiling($u / 5))
    $prefix = Join-Path $outDir "u$u"
    Write-Host "[$Label] running $u users for ${RunTimeSec}s (spawn rate $spawnRate/s)"

    $monitor = Start-Job -FilePath (Join-Path $PSScriptRoot "monitor.ps1") `
        -ArgumentList "$prefix`_resources.csv", ($RunTimeSec + 5), 2

    locust -f (Join-Path $root "locustfile.py") --host $HostUrl --headless `
        --users $u --spawn-rate $spawnRate --run-time "${RunTimeSec}s" `
        --csv $prefix --only-summary --loglevel WARNING 2>&1 | Out-File -Encoding utf8 "$prefix`_locust.log"

    Wait-Job $monitor | Out-Null
    Remove-Job $monitor
}
Write-Host "[$Label] done; results in $outDir"
