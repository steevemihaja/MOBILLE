#!/usr/bin/env python3
"""Génère un CSV de features synthétiques pour l'entraînement.

Usage:
  python generate_synthetic_features.py --samples 1000 --feature-count 15 --output data/features_synthetic.csv
"""
import argparse
from pathlib import Path

import numpy as np
import pandas as pd


def generate(samples: int, feature_count: int):
    rng = np.random.default_rng(42)
    X = rng.normal(size=(samples, feature_count))

    # construire une cible corrélée à une combinaison linéaire des features
    weights = rng.normal(size=feature_count)
    logits = X.dot(weights) + 0.5 * rng.normal(size=samples)
    probs = 1.0 / (1.0 + np.exp(-logits))
    labels = (probs > 0.5).astype(int)

    data = {f"feature_{i}": X[:, i] for i in range(feature_count)}
    df = pd.DataFrame(data)
    df["label"] = labels
    return df


def main():
    parser = argparse.ArgumentParser(description="Generate synthetic features CSV")
    parser.add_argument("--samples", type=int, default=1000)
    parser.add_argument("--feature-count", type=int, default=15)
    parser.add_argument("--output", type=str, default="data/features_synthetic.csv")
    args = parser.parse_args()

    out_path = Path(args.output)
    out_path.parent.mkdir(parents=True, exist_ok=True)

    df = generate(args.samples, args.feature_count)
    df.to_csv(out_path, index=False)
    print(f"Saved {len(df)} synthetic rows to {out_path}")


if __name__ == "__main__":
    main()
