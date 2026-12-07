import { useState } from 'react';
import { Activity, Bot, Mic, Upload, Volume2 } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Badge, Button, Card, Modal } from '..';
import { ROUTE_PATHS } from '../../routes/paths';
import { mechanicService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { AcousticAnalysisResult } from '../../types';
import {
  analyzeAcousticPcmLocally,
  captureEngineAudioFromMic,
  decodeAudioFileTo16kWav,
} from '../../utilities/acousticWav';
import { displayBikeTitle } from '../../utilities/smartGarage';

interface AcousticScannerModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function AcousticScannerModal({ isOpen, onClose }: AcousticScannerModalProps) {
  const { activeBike } = useRiderData();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [isRecording, setIsRecording] = useState(false);
  const [progress, setProgress] = useState(0);
  const [bars, setBars] = useState<number[]>(new Array(24).fill(0.12));
  const [sourceTag, setSourceTag] = useState<string>('');
  const [result, setResult] = useState<AcousticAnalysisResult | null>(null);

  const bikeName = displayBikeTitle(activeBike);

  async function processWavAndPcm(wavBase64: string, pcm: Int16Array) {
    try {
      const serverRes = await mechanicService.analyzeAudio({
        audioBase64: wavBase64,
        motorcycleModel: bikeName,
      });
      setSourceTag('python_scipy_fft');
      setResult(serverRes);
    } catch {
      const localRes = analyzeAcousticPcmLocally(pcm, bikeName);
      setSourceTag('browser_goertzel_dsp');
      setResult(localRes);
    }
  }

  async function handleStartRecording() {
    setIsRecording(true);
    setProgress(0);
    setResult(null);
    setSourceTag('');
    try {
      const { pcm, wavBase64 } = await captureEngineAudioFromMic(
        (amp) => {
          setBars((prev) => [...prev.slice(1), Math.max(0.08, Math.min(1, amp))]);
        },
        (p) => setProgress(p)
      );
      await processWavAndPcm(wavBase64, pcm);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Microphone / audio error',
        message: err instanceof Error ? err.message : 'Allow microphone permission or upload a WAV clip.',
      });
    } finally {
      setIsRecording(false);
    }
  }

  async function handleUploadAudio(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    setIsRecording(true);
    setResult(null);
    try {
      const { pcm, wavBase64 } = await decodeAudioFileTo16kWav(file);
      await processWavAndPcm(wavBase64, pcm);
    } catch (err) {
      showToast({
        type: 'error',
        title: 'Audio decode error',
        message: err instanceof Error ? err.message : 'Unable to decode audio file.',
      });
    } finally {
      setIsRecording(false);
    }
  }

  function handleDiscussInMechanic() {
    if (!result) return;
    onClose();
    navigate(
      `${ROUTE_PATHS.mechanic}?prompt=${encodeURIComponent(
        `Engine acoustic FFT scan (${Math.round(result.peakFreqHz)} Hz): ${result.displayName}. ${result.summary}`
      )}`
    );
  }

  const toneForSeverity = (sev: string) =>
    sev === 'CRITICAL'
      ? ('danger' as const)
      : sev === 'CAUTION'
        ? ('warning' as const)
        : sev === 'ADVISORY'
          ? ('cyan' as const)
          : ('success' as const);

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Acoustic Engine Anomaly Scanner"
      subtitle="Records 4s of 16kHz mono PCM audio for FFT harmonic & impulse classification"
      size="lg"
    >
      <div className="space-y-4">
        <div className="rounded-2xl border border-divider bg-graphite p-4 space-y-3">
          <div className="flex items-center justify-between text-xs">
            <span className="font-bold text-ink-secondary uppercase tracking-wider flex items-center gap-1.5">
              <Activity className="w-4 h-4 text-cyan" />
              Live Acoustic Spectrum ({bikeName})
            </span>
            <span className="font-mono text-cyan">{Math.round(progress * 100)}%</span>
          </div>

          <div className="h-20 flex items-end justify-between gap-1 px-2 rounded-xl bg-carbon py-2">
            {bars.map((val, idx) => (
              <div
                key={idx}
                className="flex-1 rounded-full bg-brand transition-all duration-75"
                style={{ height: `${Math.round(val * 100)}%` }}
              />
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <Button
              variant="primary"
              leftIcon={<Mic className="w-4 h-4" />}
              isLoading={isRecording}
              onClick={() => void handleStartRecording()}
            >
              {isRecording ? 'Listening (4s)...' : 'Record 4s Idle Engine Audio'}
            </Button>

            <label className="inline-flex items-center gap-2 rounded-xl border border-divider bg-midnight hover:border-cyan/60 px-3.5 h-10 text-xs font-semibold text-ink-primary cursor-pointer transition-colors">
              <Upload className="w-4 h-4 text-cyan" />
              <span>Upload WAV / Audio Clip</span>
              <input
                type="file"
                accept="audio/*"
                className="sr-only"
                disabled={isRecording}
                onChange={(e) => void handleUploadAudio(e)}
              />
            </label>
          </div>
        </div>

        {result && (() => {
          const invalidConditions = [
            'INSUFFICIENT_AUDIO',
            'SIGNAL_TOO_QUIET',
            'AUDIO_CLIPPED',
            'MIC_ERROR',
          ];
          const isValidScan =
            !invalidConditions.includes(result.condition) && result.confidence > 0;
          return (
            <Card
              accent={
                !isValidScan
                  ? 'warning'
                  : result.severity === 'CRITICAL'
                    ? 'danger'
                    : result.severity === 'CAUTION'
                      ? 'warning'
                      : 'success'
              }
              className="space-y-3"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Volume2 className="w-5 h-5 text-brand" />
                  <h4 className="text-sm font-extrabold text-ink-primary">{result.displayName}</h4>
                </div>
                <div className="flex items-center gap-2">
                  {sourceTag && <Badge tone="neutral">{sourceTag}</Badge>}
                  <Badge tone={!isValidScan ? 'warning' : toneForSeverity(result.severity)}>
                    {isValidScan ? `${result.severity} · ${Math.round(result.confidence * 100)}%` : 'RETAKE AUDIO'}
                  </Badge>
                </div>
              </div>

              <div className="grid grid-cols-3 gap-2 text-center text-xs">
                <div className="rounded-lg bg-graphite p-2">
                  <p className="text-ink-muted">Peak Freq</p>
                  <p className="font-bold text-cyan">{Math.round(result.peakFreqHz)} Hz</p>
                </div>
                <div className="rounded-lg bg-graphite p-2">
                  <p className="text-ink-muted">Centroid</p>
                  <p className="font-bold text-ink-primary">
                    {Math.round(result.spectralCentroidHz)} Hz
                  </p>
                </div>
                <div className="rounded-lg bg-graphite p-2">
                  <p className="text-ink-muted">Impulse Index</p>
                  <p className="font-bold text-brand">{result.impulseScore.toFixed(1)}</p>
                </div>
              </div>

              <p className="text-xs text-ink-secondary leading-relaxed">{result.summary}</p>
              {result.recommendedChecks.length > 0 && (
                <ul className="space-y-1 text-xs text-ink-primary">
                  {result.recommendedChecks.map((check) => (
                    <li key={check}>• {check}</li>
                  ))}
                </ul>
              )}

              {isValidScan && (
                <Button
                  variant="primary"
                  size="sm"
                  leftIcon={<Bot className="w-3.5 h-3.5" />}
                  onClick={handleDiscussInMechanic}
                >
                  Diagnose Sound in AI Mechanic
                </Button>
              )}
            </Card>
          );
        })()}
      </div>
    </Modal>
  );
}
