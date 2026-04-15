from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from typing import List, Optional
import numpy as np
import os

app = FastAPI(title="Deception Inference Server")


class InferRequest(BaseModel):
    transcript: Optional[str] = ""
    features: Optional[List[float]] = None
    threshold: Optional[float] = 0.4


class InferResponse(BaseModel):
    score: float
    label: str
    subtitle: str
    isLie: bool


def load_local_model():
    # Prefer TFLite if present, otherwise Keras H5
    model_dir = os.path.join(os.path.dirname(__file__), "..", "models")
    tflite_path = os.path.join(model_dir, "deception_model.tflite")
    h5_path = os.path.join(model_dir, "deception_model.h5")
    pkl_path = os.path.join(model_dir, "deception_model_sklearn.pkl")

    if os.path.exists(tflite_path):
        try:
            import tensorflow as tf
            interpreter = tf.lite.Interpreter(model_path=tflite_path)
            interpreter.allocate_tensors()
            return ("tflite", interpreter)
        except Exception:
            pass

    if os.path.exists(h5_path):
        try:
            import tensorflow as tf
            model = tf.keras.models.load_model(h5_path)
            return ("keras", model)
        except Exception:
            pass

    # Support scikit-learn pickle models as a lightweight alternative
    if os.path.exists(pkl_path):
        try:
            import joblib
            model = joblib.load(pkl_path)
            return ("sklearn", model)
        except Exception:
            pass

    return (None, None)


MODEL_KIND, MODEL = load_local_model()


@app.post("/infer", response_model=InferResponse)
def infer(req: InferRequest):
    if MODEL_KIND is None:
        raise HTTPException(status_code=503, detail="No model available on server.")

    features = None
    if req.features:
        features = np.array(req.features, dtype=np.float32)

    score = 0.0
    # If we have a model, run it
    if MODEL_KIND == "tflite":
        try:
            import tensorflow as tf
            interpreter = MODEL
            input_details = interpreter.get_input_details()
            output_details = interpreter.get_output_details()
            # Basic packing to match shape
            input_shape = input_details[0]["shape"]
            input_array = np.zeros(tuple(d if d>0 else 1 for d in input_shape[1:]), dtype=np.float32)
            if features is not None:
                # Flatten or pad
                flat = features.flatten()
                length = min(flat.size, input_array.size)
                input_array = input_array.flatten()
                input_array[:length] = flat[:length]
                input_array = input_array.reshape(input_shape)

            interpreter.set_tensor(input_details[0]["index"], input_array)
            interpreter.invoke()
            output = interpreter.get_tensor(output_details[0]["index"])
            if isinstance(output, np.ndarray):
                score = float(output.flatten().tolist()[-1])
        except Exception as ex:
            raise HTTPException(status_code=500, detail=f"TFLite inference error: {ex}")
    elif MODEL_KIND == "keras":
        try:
            model = MODEL
            inp = np.zeros((1, max(1, features.shape[0] if features is not None else 1)), dtype=np.float32)
            if features is not None:
                flat = features.flatten()
                inp[0, :min(flat.size, inp.shape[1])] = flat[:min(flat.size, inp.shape[1])]
            pred = model.predict(inp)
            score = float(pred.flatten().tolist()[-1])
        except Exception as ex:
            raise HTTPException(status_code=500, detail=f"Keras inference error: {ex}")
        elif MODEL_KIND == "sklearn":
            try:
                model = MODEL
                if features is None:
                    raise Exception("Sklearn model requires numeric features")
                inp = np.array(features, dtype=np.float32).reshape(1, -1)
                score = 0.0
                # Prefer predict_proba when available
                if hasattr(model, "predict_proba"):
                    proba = model.predict_proba(inp)
                    # probability of class '1' if present
                    score = float(proba[0][-1])
                else:
                    pred = model.predict(inp)
                    # If prediction is probability-like or binary label
                    try:
                        score = float(pred.flatten().tolist()[-1])
                    except Exception:
                        score = float(pred[0])
            except Exception as ex:
                raise HTTPException(status_code=500, detail=f"Sklearn inference error: {ex}")

    score = max(0.0, min(1.0, float(score)))
    isLie = score >= (req.threshold or 0.4)
    label = "Faux" if isLie else "Vrai"
    subtitle = "Inference serveur" + (" — audio+texte" if features is not None else " — texte seulement")

    return InferResponse(score=score, label=label, subtitle=subtitle, isLie=isLie)
