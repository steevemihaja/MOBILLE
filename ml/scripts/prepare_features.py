import argparse
import csv
from pathlib import Path
from typing import Dict

import numpy as np
import pandas as pd

from extract_features import extract_features


def load_labels(labels_csv: Path) -> Dict[str, int]:
    """Charge un CSV de labels: fichier, label (0/1)"""
    mapping = {}
    if not labels_csv.exists():
        return mapping

    df = pd.read_csv(labels_csv)
    if "filename" not in df.columns or "label" not in df.columns:
        raise RuntimeError("Le CSV de labels doit contenir les colonnes 'filename' et 'label'.")

    for _, row in df.iterrows():
        mapping[str(row["filename"])] = int(row["label"])
    return mapping


def build_feature_rows(audio_dir: Path, labels: Dict[str, int]):
    rows = []
    for p in sorted(audio_dir.iterdir()):
        if not p.is_file():
            continue
        if p.suffix.lower() not in [".wav", ".flac", ".mp3", ".m4a"]:
            continue

        try:
            feats = extract_features(str(p))
        except Exception as e:
            print(f"Skipping {p.name}: {e}")
            continue

        row = {f"feature_{i}": float(feats[i]) for i in range(len(feats))}
        row["filename"] = p.name
        if p.name in labels:
            row["label"] = int(labels[p.name])
        rows.append(row)

    return rows


def main():
    parser = argparse.ArgumentParser(description="Extraire des features d'un dossier audio et les sauver en CSV")
    parser.add_argument("--audio-dir", required=True, help="Dossier contenant fichiers audio")
    parser.add_argument("--labels-csv", default="", help="(optionnel) CSV mapping filename -> label")
    parser.add_argument("--output-csv", default="features.csv", help="CSV de sortie")

    args = parser.parse_args()
    audio_dir = Path(args.audio_dir)
    if not audio_dir.exists() or not audio_dir.is_dir():
        raise RuntimeError(f"Dossier audio introuvable: {audio_dir}")

    labels = {}
    if args.labels_csv:
        labels = load_labels(Path(args.labels_csv))

    rows = build_feature_rows(audio_dir, labels)
    if not rows:
        print("Aucune feature extraite. Vérifiez le dossier audio.")
        return

    df = pd.DataFrame(rows)
    df.to_csv(args.output_csv, index=False)
    print(f"Features saved to {args.output_csv} — rows: {len(df)}")


if __name__ == "__main__":
    main()
