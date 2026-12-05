import type { ApiEnvelope, FuelEntry } from '../types';
import { apiClient, unwrapApiEnvelope } from './apiClient';

export const fuelService = {
  getEntries(): Promise<FuelEntry[]> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<FuelEntry[]>>('api/v1/fuel/index.php')
    );
  },

  addEntry(entry: FuelEntry): Promise<FuelEntry> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<FuelEntry>>('api/v1/fuel/index.php', entry)
    );
  },

  async deleteEntry(id: string): Promise<void> {
    await unwrapApiEnvelope(
      apiClient.delete<ApiEnvelope<null>>('api/v1/fuel/index.php', {
        params: { id },
      })
    );
  },
};
