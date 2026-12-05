import type {
  ApiEnvelope,
  RiderDataBundle,
  RiderUser,
  UpdateProfilePayload,
} from '../types';
import { apiClient, unwrapApiEnvelope } from './apiClient';

export const userService = {
  getProfile(): Promise<RiderUser> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<RiderUser>>('api/v1/user/profile.php')
    );
  },

  updateProfile(payload: UpdateProfilePayload): Promise<RiderUser> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<RiderUser>>('api/v1/user/profile.php', {
        name: payload.name.trim(),
      })
    );
  },

  getRiderDataBundle(): Promise<RiderDataBundle> {
    return unwrapApiEnvelope(
      apiClient.get<ApiEnvelope<RiderDataBundle>>('api/v1/user/rider_data.php')
    );
  },

  saveRiderDataBundle(bundle: RiderDataBundle): Promise<RiderDataBundle> {
    return unwrapApiEnvelope(
      apiClient.post<ApiEnvelope<RiderDataBundle>>('api/v1/user/rider_data.php', bundle)
    );
  },
};
