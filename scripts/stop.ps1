$ErrorActionPreference = 'Stop'
$projectDirectory = Split-Path -Parent $PSScriptRoot
$processFile = Join-Path $projectDirectory 'artifacts/app-processes.json'
if (-not (Test-Path -LiteralPath $processFile)) { Write-Output 'No managed project servers recorded.'; return }
$record = Get-Content -LiteralPath $processFile | ConvertFrom-Json
foreach ($entry in @(
    @{ id = $record.backend; path = (Join-Path $projectDirectory 'backend/runtime/dictation-api.jar') },
    @{ id = $record.frontend; path = (Join-Path $projectDirectory 'frontend/node_modules/vite/bin/vite.js') }
)) {
    $process = Get-CimInstance Win32_Process -Filter "ProcessId=$($entry.id)" -ErrorAction SilentlyContinue
    if ($process) {
        if (-not $process.CommandLine.Contains($entry.path)) { throw "Process $($entry.id) does not match this project. Refusing to stop it." }
        Stop-Process -Id $entry.id -Force
        Write-Output "Stopped project process $($entry.id)"
    }
}
Remove-Item -LiteralPath $processFile
