param(
    [string]$ImageName = "deception-infer:latest",
    [switch]$Push
)

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Definition
Write-Host "Building Docker image $ImageName from $scriptDir"
docker build -t $ImageName -f (Join-Path $scriptDir "Dockerfile") $scriptDir

if ($Push) {
    Write-Host "Pushing $ImageName"
    docker push $ImageName
}

Write-Host "Done."
