import argparse
import os
from pathlib import Path

import numpy as np
import pandas as pd
from sklearn.model_selection import train_test_split


def generate_synthetic_data(n_samples=1000, feature_count=15):
    np.random.seed(42)
    X = np.random.randn(n_samples, feature_count)
    # simple synthetic label heuristic
    y = (X[:, feature_count - 2] > 0.5).astype(int)
    return X, y


def build_model(input_dim: int):
    try:
        import tensorflow as tf
    except Exception:
        raise RuntimeError("TensorFlow is required to train the model. Install ml requirements.")

    model = tf.keras.Sequential([
        tf.keras.layers.Input(shape=(input_dim,)),
        tf.keras.layers.Dense(64, activation="relu"),
        tf.keras.layers.Dropout(0.2),
        tf.keras.layers.Dense(32, activation="relu"),
        tf.keras.layers.Dense(1, activation="sigmoid")
    ])

    model.compile(optimizer="adam", loss="binary_crossentropy", metrics=["accuracy"])
    return model


def train(args):
    model_dir = Path(args.output_dir)
    model_dir.mkdir(parents=True, exist_ok=True)

    if args.data_csv and Path(args.data_csv).exists():
        df = pd.read_csv(args.data_csv)
        if "label" not in df.columns:
            raise RuntimeError("CSV attendu avec une colonne 'label' contenant 0/1.")

        X = df.drop(columns=["label"]).values.astype(float)
        y = df["label"].values.astype(int)
        print(f"Chargement des données depuis {args.data_csv} — {X.shape[0]} exemples, {X.shape[1]} features")
    else:
        print("Aucun CSV fourni — génération de données synthétiques pour démonstration.")
        X, y = generate_synthetic_data(n_samples=args.samples, feature_count=args.feature_count)

    X_train, X_test, y_train, y_test = train_test_split(X, y, test_size=args.test_size, random_state=42)

    # Try to use TensorFlow if available; otherwise fallback to scikit-learn
    try:
        import tensorflow as tf  # type: ignore
        tf_available = True
    except Exception:
        tf_available = False

    if tf_available:
        model = build_model(X.shape[1])
        callbacks = [tf.keras.callbacks.EarlyStopping(monitor="val_loss", patience=5, restore_best_weights=True)]

        model.fit(
            X_train,
            y_train,
            validation_split=0.1,
            epochs=args.epochs,
            batch_size=args.batch_size,
            callbacks=callbacks,
            verbose=1,
        )

        loss, accuracy = model.evaluate(X_test, y_test, verbose=0)
        print(f"Test accuracy: {accuracy * 100:.2f}% — loss: {loss:.4f}")

        model_path = model_dir / "deception_model.h5"
        model.save(model_path)
        print(f"Modèle Keras sauvegardé: {model_path}")

        if args.convert_tflite:
            # call converter script programmatically
            try:
                from convert_to_tflite import convert_saved_model

                convert_saved_model(str(model_path), str(model_dir / "deception_model.tflite"))
            except Exception:
                # fallback to running the script via subprocess
                import subprocess

                subprocess.run(["python", str(Path(__file__).resolve().parent / "convert_to_tflite.py")], check=False)
    else:
        # Fallback: train a simple scikit-learn classifier and save as pickle
        print("TensorFlow non disponible — basculement vers scikit-learn pour un entraînement rapide.")
        from sklearn.linear_model import LogisticRegression
        from sklearn.metrics import accuracy_score
        import joblib

        clf = LogisticRegression(max_iter=1000)
        clf.fit(X_train, y_train)
        preds = clf.predict(X_test)
        acc = accuracy_score(y_test, preds)
        print(f"Test accuracy (sklearn): {acc * 100:.2f}%")

        model_path = model_dir / "deception_model_sklearn.pkl"
        joblib.dump(clf, model_path)
        print(f"Modèle scikit-learn sauvegardé: {model_path}")


def main():
    parser = argparse.ArgumentParser(description="Entraîne un modèle de détection simple (audio/features) pour demo")
    parser.add_argument("--data-csv", help="CSV with features and 'label' column", default="")
    parser.add_argument("--output-dir", help="Directory to save models", default=str(Path(__file__).resolve().parent.parent / "models"))
    parser.add_argument("--epochs", type=int, default=30)
    parser.add_argument("--batch-size", type=int, default=32)
    parser.add_argument("--test-size", type=float, default=0.2)
    parser.add_argument("--samples", type=int, default=1000, help="Synthetic samples if no CSV provided")
    parser.add_argument("--feature-count", type=int, default=15, help="Feature vector length when generating synthetic data")
    parser.add_argument("--convert-tflite", action="store_true", help="Convert trained model to TFLite after training")

    args = parser.parse_args()
    train(args)


if __name__ == "__main__":
    main()
