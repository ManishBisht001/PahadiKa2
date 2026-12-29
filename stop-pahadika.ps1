$ErrorActionPreference = 'Stop'
$rootPath = (Resolve-Path -LiteralPath $PSScriptRoot).Path
$runtimePath = Join-Path $rootPath 'var\startup'
$statePath = Join-Path $runtimePath 'project-processes.json'
if (-not (Test-Path -LiteralPath $statePath)) { Write-Host 'No PahadiKa processes started by start-pahadika.ps1 were recorded. Nothing was stopped.'; exit 0 }

try { $state = Get-Content -LiteralPath $statePath -Raw | ConvertFrom-Json }
catch { throw "Could not read $statePath. Inspect the process record before stopping anything." }
$processSnapshot = @(Get-CimInstance Win32_Process)

function Get-DescendantIds([int]$parentId, $snapshot) {
    $children = @($snapshot | Where-Object { [int]$_.ParentProcessId -eq $parentId })
    $result = @()
    foreach ($child in $children) { $result += Get-DescendantIds ([int]$child.ProcessId) $snapshot; $result += [int]$child.ProcessId }
    return $result
}
function Stop-RecordedProcess($record, [string]$label, $snapshot) {
    if ($null -eq $record) { return $false }
    try { $process = Get-Process -Id ([int]$record.pid) -ErrorAction Stop }
    catch { Write-Host "The recorded $label process is already stopped."; return $true }
    if ($process.StartTime.ToUniversalTime().Ticks -ne [long]$record.startTicks) { Write-Host "The recorded $label PID has been reused; leaving the current process alone."; return $false }
    $details = $snapshot | Where-Object { [int]$_.ProcessId -eq [int]$record.pid } | Select-Object -First 1
    if (-not $details -or -not $details.CommandLine -or $details.CommandLine.IndexOf($rootPath, [StringComparison]::OrdinalIgnoreCase) -lt 0) {
        Write-Host "The recorded $label process no longer matches this PahadiKa project; leaving it running."
        return $false
    }
    $descendants = @(Get-DescendantIds ([int]$record.pid) $snapshot)
    foreach ($childId in $descendants) { Stop-Process -Id $childId -Force -ErrorAction SilentlyContinue }
    Stop-Process -Id ([int]$record.pid) -Force -ErrorAction SilentlyContinue
    Write-Host "Stopped the $label process started by this project script and its child processes."
    return $true
}
function Stop-IdentifiedProjectListener([int]$port, $snapshot) {
    $owners = @(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique)
    foreach ($ownerId in $owners) {
        $details = $snapshot | Where-Object { [int]$_.ProcessId -eq [int]$ownerId } | Select-Object -First 1
        if (-not $details) { continue }
        $line = [string]$details.CommandLine
        $identified = $line.IndexOf($rootPath, [StringComparison]::OrdinalIgnoreCase) -ge 0
        if ($port -eq 8081 -and $line -match 'com\.pahadika\.api\.PahadiKaApplication') { $identified = $true }
        if (-not $identified) { continue }
        $descendants = @(Get-DescendantIds ([int]$ownerId) $snapshot)
        foreach ($childId in $descendants) { Stop-Process -Id $childId -Force -ErrorAction SilentlyContinue }
        Stop-Process -Id ([int]$ownerId) -Force -ErrorAction SilentlyContinue
        Write-Host "Stopped the identified PahadiKa process on port $port (PID $ownerId)."
    }
}

$backendStopped = Stop-RecordedProcess $state.backend 'backend' $processSnapshot
$frontendStopped = Stop-RecordedProcess $state.frontend 'frontend' $processSnapshot
Stop-IdentifiedProjectListener 8081 $processSnapshot
Stop-IdentifiedProjectListener 5173 $processSnapshot
if ($backendStopped) { $state.backend = $null }
if ($frontendStopped) { $state.frontend = $null }
if ($null -eq $state.backend -and $null -eq $state.frontend) { Remove-Item -LiteralPath $statePath -Force }
else { $state | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $statePath -Encoding utf8 }
Write-Host 'PostgreSQL remains running. This script stops only its recorded PahadiKa backend/frontend processes.'
