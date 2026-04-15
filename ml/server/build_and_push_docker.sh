#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IMAGE_NAME="${1:-deception-infer:latest}"

echo "Building Docker image ${IMAGE_NAME} from ${SCRIPT_DIR}"
docker build -t "${IMAGE_NAME}" -f "${SCRIPT_DIR}/Dockerfile" "${SCRIPT_DIR}"

if [ -n "${2:-}" ]; then
  echo "Pushing ${IMAGE_NAME} to registry"
  docker push "${IMAGE_NAME}"
fi

echo "Done."
