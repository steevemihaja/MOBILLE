param(
    [string]$ProjectId,
    [string]$ImageTag = "deception-infer:latest"
)

if (-not $ProjectId) {
    Write-Error "Usage: .\build_and_push_gcr.ps1 -ProjectId <PROJECT_ID> [-ImageTag <tag>]"
    exit 1
}

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Definition
$full = "gcr.io/$ProjectId/$ImageTag"
Write-Host "Building $full"
docker build -t $full -f (Join-Path $scriptDir "Dockerfile") $scriptDir
Write-Host "Pushing $full"
docker push $full
Write-Host "Done."
