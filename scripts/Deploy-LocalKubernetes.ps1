[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Context,
    [string]$ImageRepository = 'neuroforge-nexus',
    [string]$Version = 'local',
    [switch]$Build
)
$ErrorActionPreference = 'Stop'
if ($Context -notmatch '^(docker-desktop|minikube|kind-[a-z0-9-]+)$') {
    throw 'This script only accepts an explicit local docker-desktop, minikube, or kind-* context.'
}
if ($ImageRepository -notmatch '^[a-z0-9][a-z0-9._/-]*$' -or $Version -notmatch '^[A-Za-z0-9][A-Za-z0-9._-]{0,39}$') {
    throw 'Invalid image repository or version.'
}
function Invoke-Kube {
    & kubectl --context $Context @args
    if ($LASTEXITCODE -ne 0) { throw "kubectl failed: $args" }
}
function Apply-Yaml([string]$Yaml) {
    $Yaml | & kubectl --context $Context apply -f -
    if ($LASTEXITCODE -ne 0) { throw 'kubectl apply failed' }
}
function Add-ConfigMap([string]$Name, [string]$File) {
    $yaml = Invoke-Kube -n neuroforge create configmap $Name "--from-file=$File" --dry-run=client -o yaml
    Apply-Yaml ($yaml -join [Environment]::NewLine)
}
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    Invoke-Kube get nodes | Out-Host
    $existing = Invoke-Kube get namespace neuroforge --ignore-not-found -o name
    if ($existing) { throw 'Namespace neuroforge already exists. This fresh-install script will not overwrite it.' }
    $apiImage = [string]::Concat($ImageRepository, ':', $Version)
    $uiRepo = $ImageRepository + '-ui'
    $uiImage = [string]::Concat($uiRepo, ':', $Version)
    if ($Build) {
        & docker build -t $apiImage .
        if ($LASTEXITCODE -ne 0) { throw 'Backend image build failed' }
        & docker build -f deploy/kubernetes/Dockerfile.frontend -t $uiImage frontend
        if ($LASTEXITCODE -ne 0) { throw 'Frontend image build failed' }
    }
    foreach ($image in @($apiImage, $uiImage)) {
        & docker image inspect $image --format '{{.Id}}' | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "Missing local image $image. Use -Build or build it first." }
        if ($Context -like 'kind-*') {
            & kind load docker-image $image --name $Context.Substring(5)
            if ($LASTEXITCODE -ne 0) { throw 'kind image load failed' }
        } elseif ($Context -eq 'minikube') {
            & minikube -p $Context image load $image
            if ($LASTEXITCODE -ne 0) { throw 'minikube image load failed' }
        }
    }
    Invoke-Kube create namespace neuroforge | Out-Host
    # These credentials are for the isolated local demo only.
    Invoke-Kube -n neuroforge create secret generic nexus-secrets --from-literal=DB_USERNAME=nexus --from-literal=DB_PASSWORD=nexus123 --from-literal=KEYCLOAK_ADMIN_PASSWORD=admin123 | Out-Host
    Add-ConfigMap 'nexus-realm' (Join-Path $root 'keycloak/neuroforge-realm.json')
    Add-ConfigMap 'nexus-prometheus' (Join-Path $root 'deploy/kubernetes/prometheus.local.yml')
    Add-ConfigMap 'nexus-grafana-datasource' (Join-Path $root 'monitoring/grafana/provisioning/datasources/prometheus.yml')
    Add-ConfigMap 'nexus-grafana-provisioning' (Join-Path $root 'monitoring/grafana/provisioning/dashboards/dashboards.yml')
    Add-ConfigMap 'nexus-grafana-dashboard' (Join-Path $root 'monitoring/grafana/dashboards/neuroforge.json')
    Invoke-Kube apply -f deploy/kubernetes/local-infrastructure.yaml | Out-Host
    foreach ($name in @('postgres','keycloak','kafka','redis')) {
        Invoke-Kube -n neuroforge rollout status "deployment/$name" --timeout=600s | Out-Host
    }
    $manifest = Get-Content deploy/kubernetes/nexus.yaml -Raw
    $manifest = $manifest.Replace('jdbc:postgresql://postgres.example.internal:5432/neuroforge_nexus', 'jdbc:postgresql://postgres:5432/neuroforge_nexus')
    $manifest = $manifest.Replace('https://identity.example.internal/realms/neuroforge/protocol/openid-connect/certs', 'http://keycloak:8180/realms/neuroforge/protocol/openid-connect/certs')
    $manifest = $manifest.Replace('https://identity.example.internal/realms/neuroforge', 'http://localhost:8180/realms/neuroforge')
    $manifest = $manifest.Replace('https://identity.example.internal', 'http://keycloak:8180')
    $manifest = $manifest.Replace('https://nexus.example.internal', 'http://localhost:4200,http://127.0.0.1:4200')
    $manifest = $manifest.Replace('registry.example.internal/neuroforge-nexus', $ImageRepository)
    $manifest = $manifest.Replace('neuroforge-nexus:local', $apiImage)
    $manifest = $manifest.Replace("KUBERNETES_ENABLED: 'true'", ("KUBERNETES_ENABLED: 'true'" + [Environment]::NewLine + '  KAFKA_ENABLED: "true"' + [Environment]::NewLine + '  KAFKA_BOOTSTRAP_SERVERS: kafka:9092' + [Environment]::NewLine + '  REDIS_ENABLED: "true"' + [Environment]::NewLine + '  REDIS_HOST: redis' + [Environment]::NewLine + '  MANAGEMENT_HEALTH_REDIS_ENABLED: "true"'))
    # Start the worker first so it initializes the schema and release slots.
    $manifest = $manifest.Replace('replicas: 1', 'replicas: 0')
    Apply-Yaml $manifest
    Invoke-Kube -n neuroforge scale deployment/nexus-worker --replicas=1 | Out-Host
    Invoke-Kube -n neuroforge rollout status deployment/nexus-worker --timeout=600s | Out-Host
    foreach ($name in @('nexus-blue','nexus-green')) {
        Invoke-Kube -n neuroforge scale "deployment/$name" --replicas=1 | Out-Host
        Invoke-Kube -n neuroforge rollout status "deployment/$name" --timeout=600s | Out-Host
    }
    $ui = (Get-Content deploy/kubernetes/local-frontend.yaml -Raw).Replace('neuroforge-nexus-ui:local', $uiImage)
    Apply-Yaml $ui
    Invoke-Kube apply -f deploy/kubernetes/local-observability.yaml | Out-Host
    Invoke-Kube -n neuroforge rollout status deployment/nexus-ui --timeout=600s | Out-Host
    Write-Host 'Local deployment created. In separate terminals, run the following commands'
    Write-Host "kubectl --context $Context -n neuroforge port-forward service/nexus-ui 4200:4200"
    Write-Host "kubectl --context $Context -n neuroforge port-forward service/keycloak 8180:8180"
    Write-Host "kubectl --context $Context -n neuroforge port-forward service/prometheus 9090:9090"
    Write-Host "kubectl --context $Context -n neuroforge port-forward service/grafana 3000:3000"
} finally {
    Pop-Location
}
