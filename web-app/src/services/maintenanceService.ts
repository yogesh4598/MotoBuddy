import type { ApiEnvelope, MaintenanceRecord } from '../types';
import { apiClient, unwrapApiEnvelope } from './apiClient';

export const maintenanceService = {
  getRecords(): Promise<MaintenanceRecord[]> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<MaintenanceRecord[]>>('api/v1/maintenance/index.php')
    );
  },

  addRecord(record: MaintenanceRecord): Promise<MaintenanceRecord> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<MaintenanceRecord>>('api/v1/maintenance/index.php', record)
    );
  },

  async deleteRecord(id: string): Promise<void> {
    await unwrapApiEnvelope(
      apiClient.delete<ApiEnvelope<null>>('api/v1/maintenance/index.php', {
        params: { id },
      })
    );
  },
};
