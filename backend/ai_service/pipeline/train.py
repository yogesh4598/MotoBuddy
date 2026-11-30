import os
import pickle
import pandas as pd
from sklearn.calibration import CalibratedClassifierCV
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, classification_report, confusion_matrix
from sklearn.model_selection import cross_val_score, train_test_split
from sklearn.pipeline import FeatureUnion, Pipeline
from sklearn.svm import LinearSVC


def build_feature_union():
    """Combines word n-grams and character subword n-grams to handle misspellings and phrasing variants."""
    return FeatureUnion([
        ('word_tfidf', TfidfVectorizer(
            lowercase=True,
            ngram_range=(1, 3),
            sublinear_tf=True,
            min_df=1
        )),
        ('char_tfidf', TfidfVectorizer(
            analyzer='char_wb',
            lowercase=True,
            ngram_range=(3, 5),
            sublinear_tf=True,
            min_df=2
        )),
    ])


def train_model():
    print("Loading expanded MotoBuddy dataset...")
    data_path = os.path.join(os.path.dirname(__file__), '..', 'data', 'symptoms.csv')
    df = pd.read_csv(data_path)

    total_examples = len(df)
    print(f"Total dataset size: {total_examples} examples")

    # 1. Intent Filter Model (FAULT vs AMBIGUOUS vs UNRELATED)
    print("\n--- Training Intent Filter Model ---")
    X_intent = df['symptom']
    y_intent = df['intent']

    X_train_i, X_test_i, y_train_i, y_test_i = train_test_split(
        X_intent, y_intent, test_size=0.2, random_state=42, stratify=y_intent
    )

    intent_pipeline = Pipeline([
        ('features', build_feature_union()),
        ('classifier', LogisticRegression(C=4.0, max_iter=1000))
    ])

    intent_pipeline.fit(X_train_i, y_train_i)
    intent_acc = accuracy_score(y_test_i, intent_pipeline.predict(X_test_i))
    print(f"Intent model test accuracy: {intent_acc:.4f}")
    # Refit on full intent dataset before exporting
    intent_pipeline.fit(X_intent, y_intent)

    # 2. Fault Classification Model across all 16 mechanical fault domains
    print("\n--- Training 16-Class Fault Classification Model ---")
    df_faults = df[df['intent'] == 'FAULT'].copy()
    print("\nExamples per fault category:")
    print(df_faults['fault'].value_counts())

    X = df_faults['symptom']
    y = df_faults['fault']

    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.2, random_state=42, stratify=y
    )

    model_pipeline = Pipeline([
        ('features', build_feature_union()),
        ('classifier', CalibratedClassifierCV(
            estimator=LinearSVC(C=1.2, class_weight='balanced', random_state=42),
            cv=3,
            method='sigmoid'
        ))
    ])

    print("\nRunning 5-fold cross-validation on fault training set...")
    cv_scores = cross_val_score(model_pipeline, X_train, y_train, cv=5)
    print(f"Cross-Validation Accuracy Scores: {cv_scores}")
    print(f"Mean CV Accuracy: {cv_scores.mean():.4f}")

    model_pipeline.fit(X_train, y_train)

    print("\n--- Evaluating fault model on Stratified Test Set (20%) ---")
    y_pred = model_pipeline.predict(X_test)
    test_acc = accuracy_score(y_test, y_pred)
    print(f"Test Set Accuracy: {test_acc:.4f}")
    print("\nClassification Report:")
    print(classification_report(y_test, y_pred))

    labels = sorted(y.unique())
    cm = confusion_matrix(y_test, y_pred, labels=labels)
    cm_df = pd.DataFrame(cm, index=labels, columns=labels)
    print("Confusion Matrix shape:", cm_df.shape)

    # Refit final production pipeline on 100% of fault samples
    model_pipeline.fit(X, y)

    models_dir = os.path.join(os.path.dirname(__file__), '..', 'saved_models')
    os.makedirs(models_dir, exist_ok=True)

    intent_model_path = os.path.join(models_dir, 'intent_model.pkl')
    fault_model_path = os.path.join(models_dir, 'diagnostic_model.pkl')

    with open(intent_model_path, 'wb') as f:
        pickle.dump(intent_pipeline, f)
    with open(fault_model_path, 'wb') as f:
        pickle.dump(model_pipeline, f)

    print(f"\nModels saved successfully to {models_dir}!")


if __name__ == "__main__":
    train_model()
