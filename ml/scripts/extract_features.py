import librosa
import numpy as np
import os

def extract_features(file_path):
    if not os.path.exists(file_path):
        raise FileNotFoundError(f"Fichier introuvable : {file_path}")
        
    y, sr = librosa.load(file_path, sr=None) # Garder le taux d'échantillonnage d'origine
    
    # 1. MFCCs (Timbre et texture de la voix)
    mfccs = librosa.feature.mfcc(y=y, sr=sr, n_mfcc=13)
    mfccs_mean = np.mean(mfccs.T, axis=0)
    
    # 2. Pitch (F0 - Fréquence fondamentale)
    pitches, magnitudes = librosa.piptrack(y=y, sr=sr)
    pitch = np.mean(pitches[pitches > 0]) if np.any(pitches > 0) else 0
    
    # 3. RMS Energy (Volume/Intensité)
    rms = librosa.feature.rms(y=y)
    rms_mean = np.mean(rms)
    
    # Combiner les features
    features = np.hstack([mfccs_mean, pitch, rms_mean])
    return features

if __name__ == "__main__":
    print("Script d'extraction de features initialisé.")
