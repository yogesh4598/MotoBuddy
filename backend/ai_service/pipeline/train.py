"""
MotoBuddy Multi-Model ML Training Pipeline.
Trains, cross-validates, and exports:
  1) saved_models/intent_model.pkl        (FAULT vs AMBIGUOUS vs UNRELATED)
  2) saved_models/diagnostic_model.pkl    (16-class motorcycle fault classifier)
  3) saved_models/voice_intent_model.pkl  (12-class spoken riding assistant classifier)
  4) saved_models/acoustic_model.pkl      (5-class engine acoustic FFT classifier)
"""

import json
import os
import pickle
import sys
import pandas as pd
from sklearn.calibration import CalibratedClassifierCV
from sklearn.ensemble import RandomForestClassifier
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, classification_report, confusion_matrix
from sklearn.model_selection import cross_val_score, train_test_split
from sklearn.pipeline import FeatureUnion, Pipeline
from sklearn.svm import LinearSVC

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))
from audio_analyzer import ACOUSTIC_FEATURE_COLUMNS


def build_feature_union():
    """Combines word n-grams and character subword n-grams to handle misspellings and phrasing variants."""
    return FeatureUnion([
        ("word_tfidf", TfidfVectorizer(
            lowercase=True,
            ngram_range=(1, 3),
            sublinear_tf=True,
            min_df=1,
        )),
        ("char_tfidf", TfidfVectorizer(
            analyzer="char_wb",
            lowercase=True,
            ngram_range=(3, 5),
            sublinear_tf=True,
            min_df=2,
        )),
    ])


def train_all_models():
    base_dir = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
    data_dir = os.path.join(base_dir, "data")
    models_dir = os.path.join(base_dir, "saved_models")
    os.makedirs(models_dir, exist_ok=True)

    metrics_summary = {}

    # ------------------------------------------------------------------
    # 1 & 2. Intent Filter + 16-Domain Motorcycle Diagnostic Models
    # ------------------------------------------------------------------
    sym_path = os.path.join(data_dir, "symptoms.csv")
    df = pd.read_csv(sym_path)
    print(f"Loaded symptoms dataset: {len(df)} rows")

    X_intent = df["symptom"]
    y_intent = df["intent"]
    X_tr_i, X_te_i, y_tr_i, y_te_i = train_test_split(
        X_intent, y_intent, test_size=0.2, random_state=42, stratify=y_intent
    )

    intent_pipeline = Pipeline([
        ("features", build_feature_union()),
        ("classifier", LogisticRegression(C=4.5, max_iter=1500, class_weight="balanced")),
    ])
    intent_pipeline.fit(X_tr_i, y_tr_i)
    intent_pred = intent_pipeline.predict(X_te_i)
    intent_acc = accuracy_score(y_te_i, intent_pred)
    print(f"\n[Intent Filter] Test Accuracy: {intent_acc:.4f}")
    print(classification_report(y_te_i, intent_pred))
    intent_pipeline.fit(X_intent, y_intent)

    df_faults = df[df["intent"] == "FAULT"].copy()
    print(f"[Fault Model] Training rows across {df_faults['fault'].nunique()} domains: {len(df_faults)}")

    X_f = df_faults["symptom"]
    y_f = df_faults["fault"]
    X_tr_f, X_te_f, y_tr_f, y_te_f = train_test_split(
        X_f, y_f, test_size=0.2, random_state=42, stratify=y_f
    )

    fault_pipeline = Pipeline([
        ("features", build_feature_union()),
        ("classifier", CalibratedClassifierCV(
            estimator=LinearSVC(C=1.35, class_weight="balanced", random_state=42),
            cv=3,
            method="sigmoid",
        )),
    ])
    cv_scores = cross_val_score(fault_pipeline, X_tr_f, y_tr_f, cv=5)
    print(f"[Fault Model] 5-Fold CV Mean Accuracy: {cv_scores.mean():.4f} (folds: {cv_scores})")
    fault_pipeline.fit(X_tr_f, y_tr_f)
    y_pred_f = fault_pipeline.predict(X_te_f)
    fault_acc = accuracy_score(y_te_f, y_pred_f)
    print(f"[Fault Model] Stratified 20% Test Accuracy: {fault_acc:.4f}")
    print(classification_report(y_te_f, y_pred_f))
    cm = confusion_matrix(y_te_f, y_pred_f, labels=sorted(y_f.unique()))
    print(f"[Fault Model] Confusion Matrix Shape: {cm.shape}")
    fault_pipeline.fit(X_f, y_f)

    metrics_summary["symptoms_total_rows"] = int(len(df))
    metrics_summary["intent_test_accuracy"] = round(float(intent_acc), 4)
    metrics_summary["fault_cv_mean_accuracy"] = round(float(cv_scores.mean()), 4)
    metrics_summary["fault_test_accuracy"] = round(float(fault_acc), 4)

    # ------------------------------------------------------------------
    # 3. Voice Assistant Intent Classifier (12 Spoken Rider Commands)
    # ------------------------------------------------------------------
    voice_path = os.path.join(data_dir, "voice_intents.csv")
    df_v = pd.read_csv(voice_path)
    print(f"\nLoaded voice intents dataset: {len(df_v)} rows across {df_v['intent'].nunique()} classes")

    X_v = df_v["text"]
    y_v = df_v["intent"]
    X_tr_v, X_te_v, y_tr_v, y_te_v = train_test_split(
        X_v, y_v, test_size=0.2, random_state=42, stratify=y_v
    )

    voice_pipeline = Pipeline([
        ("features", build_feature_union()),
        ("classifier", LogisticRegression(C=5.0, max_iter=1500, class_weight="balanced")),
    ])
    cv_voice = cross_val_score(voice_pipeline, X_tr_v, y_tr_v, cv=5)
    voice_pipeline.fit(X_tr_v, y_tr_v)
    y_pred_v = voice_pipeline.predict(X_te_v)
    voice_acc = accuracy_score(y_te_v, y_pred_v)
    print(f"[Voice Model] 5-Fold CV Mean: {cv_voice.mean():.4f} | Test Accuracy: {voice_acc:.4f}")
    print(classification_report(y_te_v, y_pred_v))
    voice_pipeline.fit(X_v, y_v)

    metrics_summary["voice_total_rows"] = int(len(df_v))
    metrics_summary["voice_cv_mean_accuracy"] = round(float(cv_voice.mean()), 4)
    metrics_summary["voice_test_accuracy"] = round(float(voice_acc), 4)

    # ------------------------------------------------------------------
    # 4. Acoustic Engine Anomaly Classifier (5 Audio Fault Conditions)
    # ------------------------------------------------------------------
    acoustic_path = os.path.join(data_dir, "acoustic_features.csv")
    df_a = pd.read_csv(acoustic_path)
    print(f"\nLoaded acoustic DSP dataset: {len(df_a)} rows across {df_a['condition'].nunique()} classes")

    X_a = df_a[ACOUSTIC_FEATURE_COLUMNS].values
    y_a = df_a["condition"].values
    X_tr_a, X_te_a, y_tr_a, y_te_a = train_test_split(
        X_a, y_a, test_size=0.2, random_state=42, stratify=y_a
    )

    acoustic_clf = RandomForestClassifier(
        n_estimators=180,
        max_depth=12,
        random_state=42,
        class_weight="balanced",
    )
    cv_audio = cross_val_score(acoustic_clf, X_tr_a, y_tr_a, cv=5)
    acoustic_clf.fit(X_tr_a, y_tr_a)
    y_pred_a = acoustic_clf.predict(X_te_a)
    audio_acc = accuracy_score(y_te_a, y_pred_a)
    print(f"[Acoustic Model] 5-Fold CV Mean: {cv_audio.mean():.4f} | Test Accuracy: {audio_acc:.4f}")
    print(classification_report(y_te_a, y_pred_a))
    acoustic_clf.fit(X_a, y_a)

    metrics_summary["acoustic_total_rows"] = int(len(df_a))
    metrics_summary["acoustic_cv_mean_accuracy"] = round(float(cv_audio.mean()), 4)
    metrics_summary["acoustic_test_accuracy"] = round(float(audio_acc), 4)

    # Persist all 4 serialized production models + evaluation report
    artifacts = {
        "intent_model.pkl": intent_pipeline,
        "diagnostic_model.pkl": fault_pipeline,
        "voice_intent_model.pkl": voice_pipeline,
        "acoustic_model.pkl": acoustic_clf,
    }
    for fname, obj in artifacts.items():
        with open(os.path.join(models_dir, fname), "wb") as f:
            pickle.dump(obj, f)

    with open(os.path.join(models_dir, "training_metrics.json"), "w", encoding="utf-8") as f:
        json.dump(metrics_summary, f, indent=2)

    print(f"\nAll 4 ML models saved successfully to {models_dir}!")
    print("Metrics summary:", json.dumps(metrics_summary, indent=2))


if __name__ == "__main__":
    train_all_models()
