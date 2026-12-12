param(
    [Parameter(Mandatory=$true)]
    [ValidateSet('dev','test','prod')]
    [string]$Env,

    [ValidateSet('up','down','ps','logs')]
    [string]$Action = 'up'
)

$RootDir = Resolve-Path "$PSScriptRoot\..\.."
$EnvFile = Join-Path $PSScriptRoot ".env.$Env"
$ExampleFile = Join-Path $PSScriptRoot ".env.$Env.example"

if (-not (Test-Path $EnvFile)) {
    Copy-Item $ExampleFile $EnvFile
    Write-Host "Created $EnvFile from template. Update secrets before production use." -ForegroundColor Yellow
}

$ComposeArgs = @(
    "--project-name", "ai-learning-$Env",
    "--env-file", $EnvFile,
    "-f", (Join-Path $RootDir "docker-compose.yml"),
    "-f", (Join-Path $RootDir "docker-compose.$Env.yml")
)

switch ($Action) {
    'up'   { docker compose @ComposeArgs up -d --build }
    'down' { docker compose @ComposeArgs down }
    'ps'   { docker compose @ComposeArgs ps }
    'logs' { docker compose @ComposeArgs logs -f }
}
