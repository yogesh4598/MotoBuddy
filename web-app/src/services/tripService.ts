import type { ApiEnvelope, Trip } from '../types';
import { apiClient, unwrapApiEnvelope } from './apiClient';

export const tripService = {
  getTrips(): Promise<Trip[]> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<Trip[]>>('api/v1/trips/index.php')
    );
  },

  addTrip(trip: Trip): Promise<Trip> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<Trip>>('api/v1/trips/index.php', trip)
    );
  },

  async deleteTrip(id: string): Promise<void> {
    await unwrapApiEnvelope(
      apiClient.delete<ApiEnvelope<null>>('api/v1/trips/index.php', {
        params: { id },
      })
    );
  },
};
