param([switch]$SkipGitHub)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$tokenFile = Join-Path $env:LOCALAPPDATA 'NeuroForge\sonar-token.dpapi'
$names = @('SONAR_URL','SONAR_TOKEN','SONAR_PROJECT_KEY','GITHUB_TOKEN','GITHUB_REPO')
$previous = @{}
foreach ($name in $names) { $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process') }

try {
    if (Test-Path -LiteralPath $tokenFile) {
        $secure = Get-Content -LiteralPath $tokenFile | ConvertTo-SecureString
    } else {
        $secure = Read-Host 'SonarQube token' -AsSecureString
    }
    $env:SONAR_TOKEN = [System.Net.NetworkCredential]::new('', $secure).Password
    $env:SONAR_URL = 'http://localhost:9000'
    $env:SONAR_PROJECT_KEY = 'neuroforge-nexus'
    if (-not $SkipGitHub) {
        if ([string]::IsNullOrWhiteSpace($env:GITHUB_TOKEN)) {
            $github = Read-Host 'GitHub token (press Enter to skip)' -AsSecureString
            $env:GITHUB_TOKEN = [System.Net.NetworkCredential]::new('', $github).Password
        }
        if (-not [string]::IsNullOrWhiteSpace($env:GITHUB_TOKEN)) {
            $env:GITHUB_REPO = 'shakthirupa/neuroforge'
        }
    }
    Push-Location (Join-Path $root 'backend')
    try { & mvn spring-boot:run } finally { Pop-Location }
} finally {
    foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
}