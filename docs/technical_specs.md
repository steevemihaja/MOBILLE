# DeceptionDetector

Application Android de détection de déception basée sur l'analyse audio et le Machine Learning.

## Architecture du Projet

### 1. Android App (`/android`)
- **UI** : Jetpack Compose (MVVM).
- **Audio** : Capture et prétraitement en temps réel.
- **ML** : Inférence via TensorFlow Lite (`deception_model.tflite`).
- **Stockage** : Room Database pour l'historique.

### 2. Machine Learning (`/ml`)
- **Langage** : Python.
- **Features** : Extraction de MFCC, ton, rythme, etc.
- **Modèles** : Scikit-learn (entraînement) -> TFLite (export).

## Spécifications Techniques

### Extraction de Features (ML)
Les caractéristiques audio suivantes seront extraites :
- MFCC (Mel-frequency cepstral coefficients)
- Pitch (F0)
- Intensité (RMS energy)
- Jitter & Shimmer

### Modèle ML
- Type : Random Forest ou Gradient Boosting (XGBoost/LightGBM).
- Format d'export : `.tflite`.
