param([int]$BackendWaitSeconds = 90, [int]$FrontendWaitSeconds = 60)
$ErrorActionPreference = 'Stop'
$rootPath = (Resolve-Path -LiteralPath $PSScriptRoot).Path
$runtimePath = Join-Path $rootPath 'var\startup'
$statePath = Join-Path $runtimePath 'project-processes.json'
New-Item -ItemType Directory -Path $runtimePath -Force | Out-Null

function Read-ProjectState {
    if (-not (Test-Path -LiteralPath $statePath)) { return @{ backend = $null; frontend = $null } }
    try { return Get-Content -LiteralPath $statePath -Raw | ConvertFrom-Json }
    catch { throw "Could not read the project process record at $statePath. Inspect it before starting to avoid a duplicate instance." }
}
function Save-ProjectState($value) { $value | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $statePath -Encoding utf8 }
function Get-ManagedProcess($record) {
    if ($null -eq $record) { return $null }
    try {
        $process = Get-Process -Id ([int]$record.pid) -ErrorAction Stop
        if ($process.StartTime.ToUniversalTime().Ticks -ne [long]$record.startTicks) { return $null }
        $details = Get-CimInstance Win32_Process -Filter "ProcessId = $([int]$record.pid)" -ErrorAction Stop
        if (-not $details.CommandLine -or $details.CommandLine.IndexOf($rootPath, [StringComparison]::OrdinalIgnoreCase) -lt 0) { return $null }
        return $process
    } catch { return $null }
}
function Get-PortOwner([int]$port) {
    $listeners = @(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique)
    foreach ($processId in $listeners) {
        $process = Get-CimInstance Win32_Process -Filter "ProcessId = $processId" -ErrorAction SilentlyContinue
        if ($process) {
            $commandLine = [string]$process.CommandLine
            $belongsToProject = $commandLine.IndexOf($rootPath, [StringComparison]::OrdinalIgnoreCase) -ge 0
            if ($port -eq 8081 -and $commandLine -match 'com\.pahadika\.api\.PahadiKaApplication') { $belongsToProject = $true }
            if ($belongsToProject) { return [pscustomobject]@{ pid = [int]$processId; process = $process } }
            throw "Port $port is already used by $($process.Name) (PID $processId). Close that process yourself if appropriate, then run this script again. No process was stopped."
        }
    }
    return $null
}
function Test-Ready([string]$uri) {
    try { $response = Invoke-WebRequest -Uri $uri -Method Get -TimeoutSec 3 -UseBasicParsing; return $response.StatusCode -ge 200 -and $response.StatusCode -lt 400 }
    catch { return $false }
}
function Wait-Ready([string]$label, [string]$uri, [int]$seconds) {
    $until = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $until) {
        if (Test-Ready $uri) { Write-Host "$label is ready: $uri"; return }
        Start-Sleep -Seconds 2
    }
    throw "$label did not become ready at $uri within $seconds seconds. Check the timestamped logs in $runtimePath."
}
function Start-ProjectProcess([string]$name, [string]$workingPath, [string]$command, [string]$stdoutPath, [string]$stderrPath) {
    $powershell = (Get-Command powershell.exe -ErrorAction Stop).Source
    $process = Start-Process -FilePath $powershell -ArgumentList @('-NoProfile', '-Command', $command) -WorkingDirectory $workingPath `
        -RedirectStandardOutput $stdoutPath -RedirectStandardError $stderrPath -WindowStyle Hidden -PassThru
    Start-Sleep -Milliseconds 250
    $process.Refresh()
    if ($process.HasExited) { throw "$name exited while starting. Check $stderrPath and the project log. No existing port owner was stopped." }
    return @{ pid = $process.Id; startTicks = $process.StartTime.ToUniversalTime().Ticks; root = $rootPath; name = $name }
}

$databaseService = Get-Service -Name 'postgresql-x64-19' -ErrorAction SilentlyContinue
if (-not $databaseService) { throw 'PostgreSQL service postgresql-x64-19 was not found. Check the installed service name and start PostgreSQL before retrying.' }
if ($databaseService.Status -ne 'Running') {
    try { Start-Service -Name 'postgresql-x64-19'; (Get-Service -Name 'postgresql-x64-19').WaitForStatus('Running', [TimeSpan]::FromSeconds(30)) }
    catch { throw 'PostgreSQL is stopped and could not be started by this PowerShell session. Start postgresql-x64-19, then retry. No database data was changed.' }
}
Write-Host 'PostgreSQL service is running.'

$state = Read-ProjectState
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$backendOwner = Get-PortOwner 8081
if (-not $backendOwner -and (Get-ManagedProcess $state.backend)) { Write-Host 'A backend started by this script is still starting; reusing it.' }
elseif (-not $backendOwner) {
    if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) { throw 'Maven was not found on PATH. Install Maven or use the manual startup commands in README.md.' }
    $backendLog = Join-Path $runtimePath "backend-$stamp.log"
    $backendError = Join-Path $runtimePath "backend-$stamp-error.log"
    $state.backend = Start-ProjectProcess 'backend' $rootPath "Set-Location -LiteralPath '$rootPath'; mvn -f 'backend/pom.xml' spring-boot:run" $backendLog $backendError
    Save-ProjectState $state
    Write-Host "Backend process started. Logs: $backendLog"
}
else { Write-Host "An existing PahadiKa backend owns port 8081 (PID $($backendOwner.pid)); reusing it without launching a duplicate." }
Wait-Ready 'Backend API' 'http://127.0.0.1:8081/api/v1/health' $BackendWaitSeconds

$frontendOwner = Get-PortOwner 5173
if (-not $frontendOwner -and (Get-ManagedProcess $state.frontend)) { Write-Host 'A frontend started by this script is still starting; reusing it.' }
elseif (-not $frontendOwner) {
    $npm = Get-Command npm -ErrorAction SilentlyContinue
    if (-not $npm) { throw 'npm was not found on PATH. Install Node.js or use the manual startup commands in README.md.' }
    $frontendPath = Join-Path $rootPath 'frontend'
    $frontendLog = Join-Path $runtimePath "frontend-$stamp.log"
    $frontendError = Join-Path $runtimePath "frontend-$stamp-error.log"
    $state.frontend = Start-ProjectProcess 'frontend' $frontendPath "Set-Location -LiteralPath '$frontendPath'; npm run dev -- --host 127.0.0.1 --strictPort" $frontendLog $frontendError
    Save-ProjectState $state
    Write-Host "Frontend process started. Logs: $frontendLog"
}
else { Write-Host "An existing PahadiKa frontend owns port 5173 (PID $($frontendOwner.pid)); reusing it without launching a duplicate." }
Wait-Ready 'Frontend' 'http://127.0.0.1:5173/' $FrontendWaitSeconds
Write-Host 'PahadiKa is available at http://127.0.0.1:5173/ (API port 8081).'
