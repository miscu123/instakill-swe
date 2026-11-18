# Samples CPU % and working-set memory of the backend JVM (and PostgreSQL, if running)
# every $IntervalSec seconds and appends rows to $OutFile until $DurationSec elapses.
param(
    [Parameter(Mandatory = $true)][string]$OutFile,
    [int]$DurationSec = 60,
    [int]$IntervalSec = 2
)

$cores = [Environment]::ProcessorCount
"timestamp,process,cpu_percent,memory_mb" | Out-File -Encoding utf8 $OutFile

function Get-Snapshot {
    $snap = @{}
    foreach ($name in @('java', 'postgres')) {
        $procs = Get-Process -Name $name -ErrorAction SilentlyContinue
        if ($procs) {
            $snap[$name] = [pscustomobject]@{
                Cpu = ($procs | Measure-Object -Property CPU -Sum).Sum
                Mem = ($procs | Measure-Object -Property WorkingSet64 -Sum).Sum
            }
        }
    }
    return $snap
}

$deadline = (Get-Date).AddSeconds($DurationSec)
$prev = Get-Snapshot
$prevTime = Get-Date
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds $IntervalSec
    $now = Get-Date
    $cur = Get-Snapshot
    $elapsed = ($now - $prevTime).TotalSeconds
    foreach ($name in $cur.Keys) {
        $cpuDelta = if ($prev.ContainsKey($name)) { $cur[$name].Cpu - $prev[$name].Cpu } else { 0 }
        # Normalised to total machine capacity (100% = all logical cores busy)
        $cpuPct = [math]::Round(100 * $cpuDelta / ($elapsed * $cores), 1)
        $memMb = [math]::Round($cur[$name].Mem / 1MB, 0)
        "{0},{1},{2},{3}" -f $now.ToString('HH:mm:ss'), $name, $cpuPct, $memMb | Out-File -Append -Encoding utf8 $OutFile
    }
    $prev = $cur
    $prevTime = $now
}
