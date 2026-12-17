[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'

$projectRoot = $PSScriptRoot
$pidFile = Join-Path $projectRoot '.${PROJECT_ID}-backend.pid'
$runnerJar = Join-Path $projectRoot 'target\quarkus-app\quarkus-run.jar'
$runnerJar = [System.IO.Path]::GetFullPath($runnerJar)

$trackedPid = $null
if (Test-Path $pidFile) {
    $pidText = (Get-Content -Raw $pidFile).Trim()
    $parsedPid = 0
    if ([int]::TryParse($pidText, [ref]$parsedPid) -and $parsedPid -gt 0) {
        $trackedPid = $parsedPid
    }
    else {
        Write-Warning "Arquivo PID contém um valor inválido: '$pidText'."
    }
}

$applicationProcesses = @(
    Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" -ErrorAction Stop |
        Where-Object {
            $_.CommandLine -and
            $_.CommandLine.IndexOf($runnerJar, [System.StringComparison]::OrdinalIgnoreCase) -ge 0
        }
)

if ($applicationProcesses.Count -eq 0) {
    if (Test-Path $pidFile) {
        if ($null -eq $trackedPid -or -not (Get-Process -Id $trackedPid -ErrorAction SilentlyContinue)) {
            Remove-Item $pidFile -Force
            Write-Host 'A aplicação já estava parada; arquivo PID obsoleto removido.'
        }
        else {
            Write-Warning "O PID $trackedPid pertence a outro processo; o arquivo PID foi mantido por segurança."
        }
    }
    else {
        Write-Host 'Nenhum processo desta aplicação está em execução.'
    }
    exit 0
}

$stopFailed = $false
foreach ($process in $applicationProcesses) {
    try {
        Write-Host "Parando aplicação (PID $($process.ProcessId))..."
        Stop-Process -Id $process.ProcessId -Force -ErrorAction Stop
        Wait-Process -Id $process.ProcessId -Timeout 10 -ErrorAction SilentlyContinue
        if (Get-Process -Id $process.ProcessId -ErrorAction SilentlyContinue) {
            Write-Warning "O processo PID $($process.ProcessId) ainda está ativo."
            $stopFailed = $true
        }
        else {
            Write-Host "Aplicação encerrada (PID $($process.ProcessId))."
        }
    }
    catch {
        Write-Warning "Não foi possível encerrar o PID $($process.ProcessId): $($_.Exception.Message)"
        $stopFailed = $true
    }
}

if (Test-Path $pidFile) {
    $trackedProcessWasStopped = $null -eq $trackedPid -or
        @($applicationProcesses | Where-Object { $_.ProcessId -eq $trackedPid }).Count -gt 0
    if ($trackedProcessWasStopped) {
        Remove-Item $pidFile -Force
    }
    elseif ($trackedPid -and -not (Get-Process -Id $trackedPid -ErrorAction SilentlyContinue)) {
        Remove-Item $pidFile -Force
    }
}

if ($stopFailed) {
    exit 1
}