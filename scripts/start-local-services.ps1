$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

if (-not (Test-Path -LiteralPath '.env')) {
    throw 'Crie .env a partir de .env.example e configure DATABASE_PASSWORD antes de executar.'
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw 'Docker Desktop nao encontrado. Instale-o para iniciar o PostgreSQL local.'
}
function Test-DockerReady {
    $ErrorActionPreference = 'Continue'
    docker info *> $null
    return $LASTEXITCODE -eq 0
}
if (-not (Test-DockerReady)) {
    $dockerDesktop = Join-Path $env:ProgramFiles 'Docker/Docker/Docker Desktop.exe'
    if (-not (Test-Path -LiteralPath $dockerDesktop)) { throw 'Docker Desktop nao encontrado.' }
    Start-Process -FilePath $dockerDesktop -WindowStyle Hidden
    $deadline = (Get-Date).AddSeconds(120)
    do {
        Start-Sleep -Seconds 2
        if (Test-DockerReady) { break }
    } while ((Get-Date) -lt $deadline)
    if (-not (Test-DockerReady)) { throw 'Docker Desktop nao ficou disponivel em 120 segundos.' }
}
docker compose up -d --wait --wait-timeout 120 postgres mailhog
if ($LASTEXITCODE -ne 0) { throw 'Falha ao iniciar PostgreSQL/MailHog. Verifique docker compose logs.' }
Write-Host 'Servicos locais disponiveis. Iniciando build e backend.'
