"""
Acoustic Engine Noise Analyzer for MotoBuddy.
Uses numpy & scipy FFT spectral analysis + temporal crest/impulse metrics on
16kHz 16-bit mono PCM/WAV engine audio recordings.
"""

import base64
import io
import wave
from typing import Dict, List
import numpy as np
from scipy.fft import rfft, rfftfreq
from scipy.signal import find_peaks


AUDIO_CONDITIONS: Dict[str, dict] = {
    "HEALTHY_IDLE": {
        "displayName": "Smooth Engine Idle",
        "severity": "OPTIMAL",
        "summary": "Combustion firing rhythm and upper-end mechanical valvetrain acoustics fall within normal balanced tolerances.",
        "checks": [
            "Maintain regular engine oil level and warm up gently for 30 seconds before hard acceleration.",
            "Re-scan after long highway rides or before multi-day tours for baseline comparison.",
        ],
    },
    "VALVE_TAPPET_TICK": {
        "displayName": "Valve Tappet Ticking / Clearance Clatter",
        "severity": "CAUTION",
        "summary": "Detected periodic sharp high-frequency metallic impulses (2.5–6.5 kHz) consistent with excessive valve tappet clearance or dry top-end lubrication.",
        "checks": [
            "Check engine oil level via sight glass/dipstick immediately — low oil amplifies valvetrain tick.",
            "Inspect intake and exhaust valve tappet clearances against OEM cold spec.",
            "Verify cam chain tensioner plunger is seating firmly.",
        ],
    },
    "TIMING_CHAIN_RATTLE": {
        "displayName": "Timing / Cam Chain Rattle",
        "severity": "CAUTION",
        "summary": "Broadband metallic chatter detected across 1.2–4.2 kHz with elevated spectral flatness, typical of a slack cam chain or worn guide/tensioner.",
        "checks": [
            "Inspect automatic cam chain tensioner (CCT) spring and ratchet teeth.",
            "Listen near the cylinder timing side while gently blipping throttle off-idle.",
            "Replace stretched timing chain or worn damper guides if rattle persists warm.",
        ],
    },
    "CLUTCH_BEARING_WHINE": {
        "displayName": "Clutch Basket / Primary Bearing Whine",
        "severity": "ADVISORY",
        "summary": "Prominent tonal harmonic peak in the 900 Hz – 3.0 kHz range, often linked to primary drive gear whine, clutch release bearing wear, or alternator bearing resonance.",
        "checks": [
            "Pull in the clutch lever at idle: if the whine pitch changes or disappears, inspect clutch release bearing and primary basket dampers.",
            "Inspect gearbox/engine oil for shimmering metallic particles during next drain.",
        ],
    },
    "EXHAUST_LEAK_MISFIRE": {
        "displayName": "Exhaust Header Leak / Irregular Firing",
        "severity": "CRITICAL",
        "summary": "Irregular frame-to-frame RMS combustion energy with strong sub-140 Hz pulsing, suggesting an exhaust header gasket leak, misfire, or vacuum leak.",
        "checks": [
            "Check exhaust manifold flange nuts and copper crush gasket at the cylinder head.",
            "Inspect spark plug cap, high-tension lead, and spark plug insulator for carbon tracking.",
            "Avoid sustained high-RPM riding until combustion steadiness is verified.",
        ],
    },
}


def decode_audio_samples(audio_b64: str, default_sr: int = 16000):
    clean = (audio_b64 or "").split(",")[-1].strip()
    raw_bytes = base64.b64decode(clean)

    # Try WAV header first, else treat as raw 16-bit little-endian PCM
    try:
        with wave.open(io.BytesIO(raw_bytes), "rb") as wf:
            sr = wf.getframerate() or default_sr
            channels = wf.getnchannels() or 1
            frames = wf.readframes(wf.getnframes())
            pcm = np.frombuffer(frames, dtype=np.int16).astype(np.float32)
            if channels > 1:
                pcm = pcm.reshape(-1, channels).mean(axis=1)
            return pcm / 32768.0, int(sr)
    except Exception:
        even_len = len(raw_bytes) - (len(raw_bytes) % 2)
        pcm = np.frombuffer(raw_bytes[:even_len], dtype=np.int16).astype(np.float32)
        return pcm / 32768.0, default_sr


def analyze_engine_audio(audio_b64: str, moto_model: str = "Motorcycle") -> dict:
    samples, sr = decode_audio_samples(audio_b64)
    if samples.size < sr // 4:
        return {
            "condition": "HEALTHY_IDLE",
            "displayName": "Insufficient Audio Sample",
            "severity": "ADVISORY",
            "confidence": 0.45,
            "peakFreqHz": 0.0,
            "spectralCentroidHz": 0.0,
            "impulseScore": 0.0,
            "summary": "Audio clip was too short for full FFT analysis. Hold phone ~30 cm from engine for 4 seconds.",
            "recommendedChecks": ["Record a steady 4-second clip while engine idles."],
        }

    # Remove DC offset and trim silent edge if present
    samples = samples - float(np.mean(samples))
    rms = float(np.sqrt(np.mean(samples ** 2))) + 1e-8
    if rms < 0.0025:
        return {
            "condition": "HEALTHY_IDLE",
            "displayName": "Quiet / Background Only",
            "severity": "ADVISORY",
            "confidence": 0.50,
            "peakFreqHz": 0.0,
            "spectralCentroidHz": 0.0,
            "impulseScore": 0.0,
            "summary": "Microphone signal level was very low. Move closer to the engine block (30–40 cm) while idling.",
            "recommendedChecks": ["Start engine idle and keep phone microphone pointed toward cylinder block."],
        }

    # Temporal features
    peak_amp = float(np.max(np.abs(samples)))
    crest_factor = peak_amp / rms
    zcr = float(np.mean(np.abs(np.diff(np.signbit(samples)))))

    # Short-time RMS variance for misfire / puff irregularity
    frame_size = max(int(0.05 * sr), 256)
    n_frames = len(samples) // frame_size
    if n_frames >= 4:
        frames = samples[: n_frames * frame_size].reshape(n_frames, frame_size)
        frame_rms = np.sqrt(np.mean(frames ** 2, axis=1)) + 1e-8
        rms_cv = float(np.std(frame_rms) / np.mean(frame_rms))
    else:
        rms_cv = 0.1

    # Windowed FFT power spectrum
    window = np.hanning(len(samples))
    spectrum = np.abs(rfft(samples * window))
    freqs = rfftfreq(len(samples), d=1.0 / sr)
    power = spectrum ** 2 + 1e-12
    total_power = float(np.sum(power))

    # Spectral metrics
    valid_mask = (freqs >= 25.0) & (freqs <= min(7500.0, sr / 2.0))
    v_freqs = freqs[valid_mask]
    v_power = power[valid_mask]
    v_spec = spectrum[valid_mask]

    centroid_hz = float(np.sum(v_freqs * v_power) / (np.sum(v_power) + 1e-12))
    peak_idx = int(np.argmax(v_power))
    peak_freq_hz = float(v_freqs[peak_idx])

    # Band energy ratios
    def band_ratio(f_lo: float, f_hi: float) -> float:
        m = (freqs >= f_lo) & (freqs < f_hi)
        return float(np.sum(power[m]) / total_power)

    low_ratio = band_ratio(25.0, 180.0)
    mid_ratio = band_ratio(180.0, 900.0)
    whine_ratio = band_ratio(900.0, 2800.0)
    tick_ratio = band_ratio(2800.0, 6800.0)

    # Tonal sharpness (peak vs median in whine band)
    whine_mask = (freqs >= 900.0) & (freqs < 2800.0)
    whine_tonality = 1.0
    if np.any(whine_mask):
        w_spec = spectrum[whine_mask]
        whine_tonality = float(np.max(w_spec) / (np.median(w_spec) + 1e-8))

    # Impulse envelope peaks (tappet / knock ticks)
    rectified = np.abs(samples)
    min_dist = max(int(0.015 * sr), 60)
    peaks, _ = find_peaks(rectified, height=rms * 2.8, distance=min_dist)
    peaks_per_sec = float(len(peaks) / (len(samples) / sr))

    impulse_score = round(min(10.0, (crest_factor * 0.9) + (peaks_per_sec * 0.25)), 2)

    # Multi-feature acoustic diagnostic decision
    if crest_factor >= 5.2 and (tick_ratio >= 0.14 or peaks_per_sec >= 5.0):
        cond = "VALVE_TAPPET_TICK"
        conf = min(0.93, 0.68 + 0.04 * (crest_factor - 4.0) + tick_ratio * 0.5)
    elif rms_cv >= 0.36 and low_ratio >= 0.30:
        cond = "EXHAUST_LEAK_MISFIRE"
        conf = min(0.92, 0.65 + rms_cv * 0.45)
    elif whine_tonality >= 9.5 and whine_ratio >= 0.22:
        cond = "CLUTCH_BEARING_WHINE"
        conf = min(0.90, 0.64 + (whine_tonality / 30.0) * 0.25)
    elif (tick_ratio + whine_ratio * 0.7) >= 0.36 and zcr >= 0.16:
        cond = "TIMING_CHAIN_RATTLE"
        conf = min(0.90, 0.66 + tick_ratio * 0.5)
    else:
        cond = "HEALTHY_IDLE"
        conf = min(0.91, max(0.68, 0.90 - rms_cv * 0.3))

    kb = AUDIO_CONDITIONS[cond]
    return {
        "condition": cond,
        "displayName": kb["displayName"],
        "severity": kb["severity"],
        "confidence": round(float(conf), 2),
        "peakFreqHz": round(peak_freq_hz, 1),
        "spectralCentroidHz": round(centroid_hz, 1),
        "impulseScore": impulse_score,
        "summary": f"{kb['summary']} (Analyzed {moto_model} at peak {peak_freq_hz:.0f} Hz, centroid {centroid_hz:.0f} Hz.)",
        "recommendedChecks": kb["checks"],
    }
