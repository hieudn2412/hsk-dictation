param([switch]$SkipBuild)

$ErrorActionPreference = 'Stop'
$projectDirectory = Split-Path -Parent $PSScriptRoot
$backendDirectory = Join-Path $projectDirectory 'backend'
$frontendDirectory = Join-Path $projectDirectory 'frontend'
$artifactDirectory = Join-Path $projectDirectory 'artifacts'
$runtimeDirectory = Join-Path $backendDirectory 'runtime'
$runtimeJar = Join-Path $runtimeDirectory 'dictation-api.jar'
$processFile = Join-Path $artifactDirectory 'app-processes.json'

foreach ($port in @(8080, 5173)) {
    if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
        throw "Port $port is in use. Stop the existing project server before starting."
    }
}
foreach ($name in @('DATASET_DIRECTORY', 'DATABASE_URL', 'SPRING_PROFILES_ACTIVE', 'PORT', 'API_PROXY_TARGET')) {
    if ([Environment]::GetEnvironmentVariable($name, 'Process')) {
        throw "Environment variable $name overrides the default setup. Clear it before using this launcher."
    }
}
if (-not (Test-Path -LiteralPath (Join-Path $projectDirectory 'data/processed/hsk3/lessons.json'))) {
    throw 'Prepare the dataset first: python scripts/prepare_hsk3.py'
}

New-Item -ItemType Directory -Path $artifactDirectory, $runtimeDirectory -Force | Out-Null
if (-not $SkipBuild) {
    Push-Location $backendDirectory
    try {
        & mvn clean package
        if ($LASTEXITCODE -ne 0) { throw 'Backend build failed.' }
    } finally { Pop-Location }
    Push-Location $frontendDirectory
    try {
        & npm.cmd run build
        if ($LASTEXITCODE -ne 0) { throw 'Frontend build failed.' }
    } finally { Pop-Location }
}

# Run a copy outside target so Maven clean can rebuild while the app is running.
Copy-Item -LiteralPath (Join-Path $backendDirectory 'target/dictation-api-0.1.0.jar') -Destination $runtimeJar -Force
$javaExecutable = (Get-Command java.exe).Source
if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/java.exe'))) {
    $javaExecutable = Join-Path $env:JAVA_HOME 'bin/java.exe'
}
$apiProcess = $null
$webProcess = $null
try {
    $apiProcess = Start-Process -FilePath $javaExecutable -ArgumentList @('-Xms64m', '-Xmx256m', '-jar', ('"{0}"' -f $runtimeJar)) -WorkingDirectory $backendDirectory -WindowStyle Hidden -RedirectStandardOutput (Join-Path $artifactDirectory 'backend.log') -RedirectStandardError (Join-Path $artifactDirectory 'backend-error.log') -PassThru
    $viteScript = Join-Path $frontendDirectory 'node_modules/vite/bin/vite.js'
    $webProcess = Start-Process -FilePath (Get-Command node.exe).Source -ArgumentList @(('"{0}"' -f $viteScript), 'preview', '--host', '127.0.0.1') -WorkingDirectory $frontendDirectory -WindowStyle Hidden -RedirectStandardOutput (Join-Path $artifactDirectory 'frontend.log') -RedirectStandardError (Join-Path $artifactDirectory 'frontend-error.log') -PassThru
    $ready = $false
    for ($attempt = 0; $attempt -lt 40; $attempt++) {
        if ($apiProcess.HasExited -or $webProcess.HasExited) { throw 'Server exited. Check artifacts/backend-error.log and artifacts/frontend-error.log.' }
        try {
            $catalog = Invoke-RestMethod 'http://127.0.0.1:8080/api/catalog' -TimeoutSec 1
            if ($catalog.source -ne 'HSK 3.0' -or $catalog.totalLessons -ne 30 -or @($catalog.hskLevels | Where-Object { $_.count -eq 15 }).Count -ne 2) {
                # HTTP starts before the transactional dataset import finishes.
                Start-Sleep -Milliseconds 500
                continue
            }
            $ready = $true
            break
        } catch { }
        Start-Sleep -Milliseconds 500
    }
    if (-not $ready) { throw 'Expected 30 HSK 3.0 lessons (15 per level) before startup timeout. Check artifacts/backend.log and dataset/database configuration.' }
    $webCatalog = Invoke-RestMethod 'http://127.0.0.1:5173/api/catalog' -TimeoutSec 5
    if ($webCatalog.source -ne 'HSK 3.0' -or $webCatalog.totalLessons -ne 30) {
        throw 'Frontend proxy did not return the 30 HSK 3.0 lessons.'
    }
    @{ backend = $apiProcess.Id; frontend = $webProcess.Id; url = 'http://127.0.0.1:5173'; api = 'http://127.0.0.1:8080'; profile = 'hsk3' } | ConvertTo-Json | Set-Content -LiteralPath $processFile
    Write-Output 'Ready: http://127.0.0.1:5173 (30 HSK 3.0 lessons)'
} catch {
    foreach ($process in @($webProcess, $apiProcess)) {
        if ($process -and -not $process.HasExited) { Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue }
    }
    throw
}
