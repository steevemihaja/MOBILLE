#!/usr/bin/env bash
set -euo pipefail

if [ -z "${1:-}" ]; then
  echo "Usage: $0 <GCP_PROJECT_ID> [image_tag]"
  exit 1
fi

PROJECT_ID="$1"
IMAGE_TAG="${2:-deception-infer:latest}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FULL_TAG="gcr.io/${PROJECT_ID}/${IMAGE_TAG}"

echo "Building ${FULL_TAG}"
docker build -t "${FULL_TAG}" -f "${SCRIPT_DIR}/Dockerfile" "${SCRIPT_DIR}"
echo "Pushing ${FULL_TAG}"
docker push "${FULL_TAG}"

echo "Done."
