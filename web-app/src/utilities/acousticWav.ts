import type { AcousticAnalysisResult } from '../types';

const TARGET_SAMPLE_RATE = 16000;
const RECORD_SECONDS = 4;

/**
 * Downsamples float32 audio buffer cleanly to 16kHz PCM16 Int16Array.
 */
function downsampleFloat32To16kPcm(samples: Float32Array, sourceRate: number): Int16Array {
  if (sourceRate === TARGET_SAMPLE_RATE) {
    const out = new Int16Array(samples.length);
    for (let i = 0; i < samples.length; i++) {
      const s = Math.max(-1, Math.min(1, samples[i]));
      out[i] = s < 0 ? s * 32768 : s * 32767;
    }
    return out;
  }

  const ratio = sourceRate / TARGET_SAMPLE_RATE;
  const newLength = Math.floor(samples.length / ratio);
  const out = new Int16Array(newLength);
  for (let i = 0; i < newLength; i++) {
    const start = Math.floor(i * ratio);
    const end = Math.min(samples.length, Math.floor((i + 1) * ratio));
    let sum = 0;
    let count = 0;
    for (let j = start; j < end; j++) {
      sum += samples[j];
      count++;
    }
    const avg = count > 0 ? sum / count : 0;
    const s = Math.max(-1, Math.min(1, avg));
    out[i] = s < 0 ? s * 32768 : s * 32767;
  }
  return out;
}

export function encodePcm16ToWavBase64(pcm: Int16Array, sampleRate = TARGET_SAMPLE_RATE): string {
  const dataBytes = pcm.length * 2;
  const buffer = new ArrayBuffer(44 + dataBytes);
  const view = new DataView(buffer);

  const writeStr = (offset: number, str: string) => {
    for (let i = 0; i < str.length; i++) view.setUint8(offset + i, str.charCodeAt(i));
  };

  writeStr(0, 'RIFF');
  view.setUint32(4, 36 + dataBytes, true);
  writeStr(8, 'WAVE');
  writeStr(12, 'fmt ');
  view.setUint32(16, 16, true); // PCM chunk
  view.setUint16(20, 1, true); // PCM format
  view.setUint16(22, 1, true); // Mono
  view.setUint32(24, sampleRate, true);
  view.setUint32(28, sampleRate * 2, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  writeStr(36, 'data');
  view.setUint32(40, dataBytes, true);

  let offset = 44;
  for (let i = 0; i < pcm.length; i++) {
    view.setInt16(offset, pcm[i], true);
    offset += 2;
  }

  const bytes = new Uint8Array(buffer);
  let binary = '';
  const chunkSize = 0x8000;
  for (let i = 0; i < bytes.length; i += chunkSize) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunkSize));
  }
  return btoa(binary);
}

/**
 * Records 4 seconds of microphone audio via Web Audio API and returns 16kHz PCM16 + base64 WAV.
 */
export async function captureEngineAudioFromMic(
  onAmplitudeSample: (level: number) => void,
  onProgress: (progress: number) => void
): Promise<{ pcm: Int16Array; wavBase64: string }> {
  if (!navigator.mediaDevices?.getUserMedia) {
    throw new Error('Browser microphone recording API is unavailable on this connection/device.');
  }
  const stream = await navigator.mediaDevices.getUserMedia({
    audio: {
      echoCancellation: false,
      noiseSuppression: false,
      autoGainControl: false,
    },
  });

  const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
  const ctx = new AudioCtx();
  const source = ctx.createMediaStreamSource(stream);
  const processor = ctx.createScriptProcessor(2048, 1, 1);

  const chunks: Float32Array[] = [];
  const startTime = Date.now();
  const targetMs = RECORD_SECONDS * 1000;

  return new Promise((resolve, reject) => {
    let settled = false;

    const cleanup = () => {
      try {
        processor.disconnect();
        source.disconnect();
      } catch {
        // Ignore disconnect errors
      }
      stream.getTracks().forEach((t) => t.stop());
      void ctx.close();
    };

    processor.onaudioprocess = (evt) => {
      if (settled) return;
      const input = evt.inputBuffer.getChannelData(0);
      chunks.push(new Float32Array(input));

      let sumSq = 0;
      for (let i = 0; i < input.length; i++) sumSq += input[i] * input[i];
      const rms = Math.sqrt(sumSq / Math.max(1, input.length));
      onAmplitudeSample(Math.min(1, rms * 5));

      const elapsed = Date.now() - startTime;
      const progress = Math.min(1, elapsed / targetMs);
      onProgress(progress);

      if (elapsed >= targetMs) {
        settled = true;
        cleanup();
        const totalSamples = chunks.reduce((acc, c) => acc + c.length, 0);
        const merged = new Float32Array(totalSamples);
        let pos = 0;
        for (const chunk of chunks) {
          merged.set(chunk, pos);
          pos += chunk.length;
        }
        const pcm = downsampleFloat32To16kPcm(merged, ctx.sampleRate);
        const wavBase64 = encodePcm16ToWavBase64(pcm, TARGET_SAMPLE_RATE);
        onProgress(1);
        resolve({ pcm, wavBase64 });
      }
    };

    try {
      source.connect(processor);
      processor.connect(ctx.destination);
    } catch (err) {
      settled = true;
      cleanup();
      reject(err instanceof Error ? err : new Error('Microphone audio graph initialization failed.'));
    }
  });
}

export async function decodeAudioFileTo16kWav(
  file: File
): Promise<{ pcm: Int16Array; wavBase64: string }> {
  const arr = await file.arrayBuffer();
  const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
  const ctx = new AudioCtx();
  try {
    const decoded = await ctx.decodeAudioData(arr);
    const channel = decoded.getChannelData(0);
    const maxLen = Math.min(channel.length, Math.floor(decoded.sampleRate * 6));
    const slice = channel.subarray(0, maxLen);
    const pcm = downsampleFloat32To16kPcm(slice, decoded.sampleRate);
    return { pcm, wavBase64: encodePcm16ToWavBase64(pcm, TARGET_SAMPLE_RATE) };
  } finally {
    void ctx.close();
  }
}

function goertzelPower(samples: Float32Array, length: number, sampleRate: number, freqHz: number): number {
  const omega = (2 * Math.PI * freqHz) / sampleRate;
  const coeff = 2 * Math.cos(omega);
  let q1 = 0;
  let q2 = 0;
  for (let i = 0; i < length; i++) {
    const q0 = coeff * q1 - q2 + samples[i];
    q2 = q1;
    q1 = q0;
  }
  return Math.max(0, q1 * q1 + q2 * q2 - coeff * q1 * q2) / Math.max(1, length);
}

/**
 * Offline Goertzel spectral + impulse fallback matching AcousticEngineAnalyzer.kt.
 */
export function analyzeAcousticPcmLocally(
  pcm: Int16Array,
  motoModel: string
): AcousticAnalysisResult {
  const sr = TARGET_SAMPLE_RATE;
  if (pcm.length < sr / 4) {
    return {
      condition: 'INSUFFICIENT_AUDIO',
      displayName: 'Short Audio Sample',
      severity: 'ADVISORY',
      confidence: 0,
      peakFreqHz: 0,
      spectralCentroidHz: 0,
      impulseScore: 0,
      summary: 'Recording too short for FFT classification. Hold mic near the engine block for 4 seconds.',
      recommendedChecks: ['Keep engine idling cleanly while scanning.'],
    };
  }

  const norm = new Float32Array(pcm.length);
  let sumSq = 0;
  let peakAmp = 0;
  let zc = 0;
  let clippedCount = 0;
  for (let i = 0; i < pcm.length; i++) {
    const v = pcm[i] / 32768;
    norm[i] = v;
    sumSq += v * v;
    const av = Math.abs(v);
    if (av > peakAmp) peakAmp = av;
    if (av >= 0.98) clippedCount++;
    if (i > 0 && (norm[i] >= 0) !== (norm[i - 1] >= 0)) zc++;
  }
  const rms = Math.sqrt(sumSq / norm.length) + 1e-8;
  if (rms < 0.004) {
    return {
      condition: 'SIGNAL_TOO_QUIET',
      displayName: 'Quiet / Silence Detected',
      severity: 'ADVISORY',
      confidence: 0,
      peakFreqHz: 0,
      spectralCentroidHz: 0,
      impulseScore: 0,
      summary: 'Audio signal level was too low (silence or background noise). Start the engine idle and hold mic ~30 cm from the cylinder head.',
      recommendedChecks: ['Re-scan with engine idling above ambient noise.'],
    };
  }
  const clippedRatio = clippedCount / norm.length;
  if (clippedRatio > 0.2) {
    return {
      condition: 'AUDIO_CLIPPED',
      displayName: 'Audio Distorted / Clipped',
      severity: 'ADVISORY',
      confidence: 0,
      peakFreqHz: 0,
      spectralCentroidHz: 0,
      impulseScore: 0,
      summary: `Input audio saturated (${Math.round(clippedRatio * 100)}% clipped samples from exhaust blast or wind). Move mic further from exhaust.`,
      recommendedChecks: ['Hold mic ~35–40 cm sideways from the engine casing away from wind.'],
    };
  }

  const crestFactor = peakAmp / rms;
  const zcr = zc / norm.length;

  const frameLen = Math.max(256, Math.floor(0.05 * sr));
  const nFrames = Math.max(1, Math.floor(norm.length / frameLen));
  const frameRms: number[] = [];
  for (let f = 0; f < nFrames; f++) {
    let s = 0;
    const offset = f * frameLen;
    for (let k = 0; k < frameLen; k++) {
      const x = norm[offset + k];
      s += x * x;
    }
    frameRms.push(Math.sqrt(s / frameLen));
  }
  const meanRms = Math.max(1e-8, frameRms.reduce((a, b) => a + b, 0) / frameRms.length);
  const stdRms = Math.sqrt(
    frameRms.reduce((acc, v) => acc + (v - meanRms) ** 2, 0) / frameRms.length
  );
  const rmsCv = stdRms / meanRms;

  const sliceLen = Math.min(4096, norm.length);
  const probeFreqs = [60, 110, 220, 450, 950, 1600, 2400, 3400, 4600];
  let maxEnergy = -1;
  let peakHz = 110;
  let weightedHz = 0;
  let energySum = 0;
  let highEnergy = 0;
  let lowEnergy = 0;

  for (const fHz of probeFreqs) {
    const e = goertzelPower(norm, sliceLen, sr, fHz);
    weightedHz += fHz * e;
    energySum += e;
    if (e > maxEnergy) {
      maxEnergy = e;
      peakHz = fHz;
    }
    if (fHz <= 180) lowEnergy += e;
    if (fHz >= 2400) highEnergy += e;
  }

  const centroid = Math.round(weightedHz / Math.max(1e-8, energySum));
  const highRatio = highEnergy / Math.max(1e-8, energySum);
  const lowRatio = lowEnergy / Math.max(1e-8, energySum);
  const impulseScore = Math.round(Math.min(10, Math.max(0.5, crestFactor * 0.9 + highRatio * 6)) * 10) / 10;

  if (crestFactor >= 5.2 && highRatio >= 0.25) {
    return {
      condition: 'VALVE_TAPPET_TICK',
      displayName: 'Valve Tappet Ticking / Clatter',
      severity: 'CAUTION',
      confidence: 0.81,
      peakFreqHz: peakHz,
      spectralCentroidHz: centroid,
      impulseScore,
      summary: `Sharp high-frequency metallic impulses detected on ${motoModel} (~${peakHz} Hz). Indicates possible loose valve tappet clearance or low top-end oil.`,
      recommendedChecks: [
        'Verify engine oil sight-glass level immediately.',
        'Inspect valve tappet clearances when engine is cold.',
        'Check cam chain tensioner operation.',
      ],
    };
  }

  if (rmsCv >= 0.36 && lowRatio >= 0.3) {
    return {
      condition: 'EXHAUST_LEAK_MISFIRE',
      displayName: 'Exhaust Leak / Irregular Idle',
      severity: 'CRITICAL',
      confidence: 0.8,
      peakFreqHz: peakHz,
      spectralCentroidHz: centroid,
      impulseScore,
      summary: `Irregular combustion amplitude pulses detected on ${motoModel}. May signal an exhaust header leak or ignition misfire.`,
      recommendedChecks: [
        'Check exhaust flange nuts & copper gasket on cold engine.',
        'Inspect spark plug cap and ignition lead.',
      ],
    };
  }

  if (zcr >= 0.18 && highRatio >= 0.3) {
    return {
      condition: 'TIMING_CHAIN_RATTLE',
      displayName: 'Timing / Cam Chain Rattle',
      severity: 'CAUTION',
      confidence: 0.77,
      peakFreqHz: peakHz,
      spectralCentroidHz: centroid,
      impulseScore,
      summary: `Sustained mid-high metallic chatter detected on ${motoModel} (centroid ${centroid} Hz), consistent with a loose cam chain.`,
      recommendedChecks: [
        'Inspect automatic cam chain tensioner plunger.',
        'Avoid hard revving until timing side rattle is checked.',
      ],
    };
  }

  return {
    condition: 'HEALTHY_IDLE',
    displayName: 'Smooth Engine Idle',
    severity: 'OPTIMAL',
    confidence: 0.84,
    peakFreqHz: peakHz,
    spectralCentroidHz: centroid,
    impulseScore,
    summary: `Balanced combustion rhythm and valvetrain acoustics detected on ${motoModel} (centroid ${centroid} Hz).`,
    recommendedChecks: ['Engine acoustics appear healthy. Keep regular oil intervals.'],
  };
}
