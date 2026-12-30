const TOKEN_KEY = 'pet_service_token';
const REFRESH_TOKEN_KEY = 'pet_service_refresh_token';

export const authToken = {
  get() {
    return localStorage.getItem(TOKEN_KEY);
  },
  set(token: string) {
    localStorage.setItem(TOKEN_KEY, token);
  },
  getRefresh() {
    return localStorage.getItem(REFRESH_TOKEN_KEY);
  },
  setRefresh(token: string) {
    localStorage.setItem(REFRESH_TOKEN_KEY, token);
  },
  setSession(accessToken: string, refreshToken: string) {
    this.set(accessToken);
    this.setRefresh(refreshToken);
  },
  clear() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
  },
};
