FastAPI inference server
========================

This folder contains a minimal FastAPI server (`app.py`) to host a trained model (Keras `.h5` or TFLite `.tflite`).

Run locally (Python env):

- Create virtualenv and install requirements:
  - `python -m venv .venv && .venv\Scripts\activate` (Windows) or `python3 -m venv .venv && source .venv/bin/activate` (Linux/macOS)
  - `pip install -r ../requirements.txt`
- Place your model file in `models/` (e.g. `models/deception_model.h5` or `models/deception_model.tflite`).
- Start the server:
  - `uvicorn app:app --host 0.0.0.0 --port 8000`

Docker (build & run):

- From `ml/server` directory:
  - `docker build -t deception-infer:latest .`
  - Run with a mounted models directory: `docker run -p 8000:8000 -v "$(pwd)/models:/app/models" deception-infer:latest`

Cloud Deploy (example: Google Cloud Run):

- Push the built image to a container registry (GCR/Artifact Registry or Docker Hub)
- Deploy to Cloud Run (or other serverless/container provider) and ensure the service is reachable by the Android app.

Notes:
- The server expects POST `/infer` with JSON containing features and/or transcript (see `app.py`).
- Secure your endpoint (API key / HTTPS) before exposing it publicly.

Model formats supported
----------------------
- `deception_model.tflite` — TensorFlow Lite model for efficient on-device inference.
- `deception_model.h5` — Keras saved model (will be used if present and TFLite not available).
- `deception_model_sklearn.pkl` — scikit-learn pickle (joblib) model: a lightweight alternative when TensorFlow is not required.

If multiple models are present, the server prefers TFLite, then Keras `.h5`, then scikit-learn `.pkl`.

CI / CD (GitHub Actions)
------------------------

This repository includes a workflow at `.github/workflows/publish-inference-server.yml` that can build and push the `ml/server` Docker image to Docker Hub or Google Container Registry (GCR).

Secrets to configure in GitHub (repository Settings → Secrets):
- `DOCKERHUB_USERNAME` and `DOCKERHUB_PASSWORD` — optional, to push to Docker Hub as `${{ secrets.DOCKERHUB_USERNAME }}/deception-infer:latest`
- `GCP_SA_KEY` — optional, a Google service account JSON (base64 or raw) with permission to push to GCR
- `GCP_PROJECT_ID` — required when using `GCP_SA_KEY`

Local helper scripts
--------------------
- Bash: `build_and_push_docker.sh`, `build_and_push_gcr.sh` (make executable with `chmod +x`)
- PowerShell: `build_and_push_docker.ps1`, `build_and_push_gcr.ps1`
- Makefile with `make build`, `make push`, `make gcr-build`, `make gcr-push`

Example local build & push (Docker Hub):

```bash
cd ml/server
./build_and_push_docker.sh mydockerhubuser/deception-infer:latest mydockerhubuser/deception-infer:latest
# or using Makefile
IMAGE=mydockerhubuser/deception-infer:latest make build-push
```

Example local build & push (GCR):

```bash
# Authenticate with gcloud first: gcloud auth login && gcloud auth configure-docker
cd ml/server
./build_and_push_gcr.sh my-gcp-project-id
```

Security & notes
----------------
- Keep model files out of source control; mount `ml/models` into the container at runtime.
- Use HTTPS and an API key or IAM to protect the inference endpoint.

