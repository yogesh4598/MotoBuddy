import type { ApiEnvelope, Motorcycle } from '../types';
import { apiClient, unwrapApiEnvelope } from './apiClient';

export const motorcycleService = {
  getMotorcycles(): Promise<Motorcycle[]> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<Motorcycle[]>>('api/v1/motorcycles/index.php')
    );
  },

  saveMotorcycle(motorcycle: Motorcycle): Promise<Motorcycle> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<Motorcycle>>('api/v1/motorcycles/index.php', motorcycle)
    );
  },

  async deleteMotorcycle(id: string): Promise<void> {
    await unwrapApiEnvelope(
      apiClient.delete<ApiEnvelope<null>>('api/v1/motorcycles/index.php', {
        params: { id },
      })
    );
  },
};
