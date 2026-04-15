import argparse
from pathlib import Path

import tensorflow as tf


def convert_saved_model(input_model: str, output_path: str):
    model_path = Path(input_model)
    tflite_path = Path(output_path)

    if not model_path.exists():
        raise FileNotFoundError(f"Model not found: {model_path}")

    model = tf.keras.models.load_model(str(model_path))
    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    tflite_model = converter.convert()

    tflite_path.parent.mkdir(parents=True, exist_ok=True)
    with open(tflite_path, "wb") as f:
        f.write(tflite_model)

    print(f"TFLite model written to {tflite_path}")


def main():
    parser = argparse.ArgumentParser(description="Convert a Keras .h5 model to TFLite")
    parser.add_argument("--input", help="Path to input .h5 model", default=str(Path(__file__).resolve().parent.parent / "models" / "deception_model.h5"))
    parser.add_argument("--output", help="Path for output .tflite", default=str(Path(__file__).resolve().parent.parent / "models" / "deception_model.tflite"))
    args = parser.parse_args()
    convert_saved_model(args.input, args.output)


if __name__ == "__main__":
    main()
