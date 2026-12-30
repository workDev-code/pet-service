import { apiClient } from '../../shared/api/apiClient';
import { NotificationInboxResponse } from '../../shared/types/domain';

export async function listNotifications() {
  const { data } = await apiClient.get<NotificationInboxResponse>('/notifications');
  return data;
}

export async function markNotificationRead(id: number) {
  await apiClient.patch(`/notifications/${id}/read`);
}

export async function markAllNotificationsRead() {
  await apiClient.post('/notifications/read-all');
}
