import type {
  AcousticAnalysisResult,
  AnalyzeAudioPayload,
  ApiEnvelope,
  ChatRequestPayload,
  ChatResponseData,
  IdentifyBikePayload,
  IdentifyBikeResult,
  InspectWearPayload,
  InspectWearResult,
  MechanicMessage,
  MechanicSession,
  ParseBillPayload,
  ParsedServiceBill,
  VoiceIntentPayload,
  VoiceIntentResult,
} from '../types';
import { apiClient, unwrapApiEnvelope } from './apiClient';

export const mechanicService = {
  getSessions(): Promise<MechanicSession[]> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<MechanicSession[]>>('api/v1/mechanic/sessions.php')
    );
  },

  createSession(title: string): Promise<MechanicSession> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<MechanicSession>>('api/v1/mechanic/sessions.php', { title })
    );
  },

  getMessages(sessionId: string): Promise<MechanicMessage[]> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<MechanicMessage[]>>('api/v1/mechanic/messages.php', {
        params: { session_id: sessionId },
      })
    );
  },

  sendChatMessage(payload: ChatRequestPayload): Promise<ChatResponseData> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<ChatResponseData>>('api/v1/mechanic/chat.php', payload, {
        timeout: 12000,
      })
    );
  },

  identifyBike(payload: IdentifyBikePayload): Promise<IdentifyBikeResult> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<IdentifyBikeResult>>(
        'api/v1/mechanic/identify_bike.php',
        payload,
        { timeout: 12000 }
      )
    );
  },

  inspectWear(payload: InspectWearPayload): Promise<InspectWearResult> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<InspectWearResult>>(
        'api/v1/mechanic/inspect_wear.php',
        payload,
        { timeout: 12000 }
      )
    );
  },

  parseBill(payload: ParseBillPayload): Promise<ParsedServiceBill> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<ParsedServiceBill>>(
        'api/v1/mechanic/parse_bill.php',
        payload,
        { timeout: 12000 }
      )
    );
  },

  analyzeAudio(payload: AnalyzeAudioPayload): Promise<AcousticAnalysisResult> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<AcousticAnalysisResult>>(
        'api/v1/mechanic/analyze_audio.php',
        payload,
        { timeout: 14000 }
      )
    );
  },

  voiceIntent(payload: VoiceIntentPayload): Promise<VoiceIntentResult> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<VoiceIntentResult>>(
        'api/v1/mechanic/voice_intent.php',
        payload,
        { timeout: 8000 }
      )
    );
  },
};
