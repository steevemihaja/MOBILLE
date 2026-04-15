ML pipeline and deployment guide
================================

This folder contains scripts to prepare features, train a simple Keras model and convert it to TFLite, and a server to serve the model.

Quick workflow:

1. Prepare features from audio files
   - `python ml/scripts/prepare_features.py --audio-dir path/to/audio --labels-csv path/to/labels.csv --output-csv features.csv`
   - `labels.csv` should have columns: `filename,label` where label is `0` (truth) or `1` (lie).

2. Train a model
   - `python ml/scripts/train_model.py --data-csv features.csv --output-dir ml/models --epochs 50`
   - If you don't provide `--data-csv`, the script trains on synthetic data for demonstration.

3. Convert to TFLite (optional)
   - `python ml/scripts/convert_to_tflite.py --input ml/models/deception_model.h5 --output ml/models/deception_model.tflite`

4. Run inference server locally
   - See `ml/server/README.md` for Docker and local instructions.

5. Deploy to cloud (example: Google Cloud Run)
   - Build and push Docker image, then deploy Cloud Run referencing the image.
   - Secure the endpoint (API key, IAM, TLS) and update Android app settings with the public URL.

Notes & Recommendations
-----------------------
- The provided trainer is a minimal example. For production you should:
  - Use a larger labeled dataset with representative audio and transcripts.
  - Split train/val/test and perform cross-validation.
  - Consider data augmentation (noise, pitch shifts) to improve robustness.
  - Monitor false positive/negative rates and tune thresholds.

- Ethical & legal: collecting audio and inferring deception has serious privacy and legal implications. Ensure informed consent and comply with local laws.
