export function formatDateTime(value: string, locale?: string) {
  return new Intl.DateTimeFormat(locale, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value));
}

export function formatTime(value: string, locale?: string) {
  return new Intl.DateTimeFormat(locale, {
    timeStyle: 'short',
  }).format(new Date(value));
}

export function formatDurationMinutes(value: number, t?: (key: 'schedule.minutes' | 'schedule.hours' | 'schedule.hoursMinutes', params?: Record<string, string | number>) => string) {
  const hours = Math.floor(value / 60);
  const minutes = value % 60;

  if (hours === 0) return t ? t('schedule.minutes', { count: minutes }) : `${minutes} min`;
  if (minutes === 0) return t ? t('schedule.hours', { count: hours }) : `${hours} hr`;
  return t ? t('schedule.hoursMinutes', { hours, minutes }) : `${hours} hr ${minutes} min`;
}

export function formatCurrency(value: number, locale?: string) {
  return new Intl.NumberFormat(locale, {
    style: 'currency',
    currency: 'USD',
  }).format(value);
}

export function toOffsetDateTimeString(value: string) {
  const date = new Date(value);
  const pad = (part: number) => String(Math.abs(part)).padStart(2, '0');
  const offsetMinutes = -date.getTimezoneOffset();
  const sign = offsetMinutes >= 0 ? '+' : '-';
  const hours = Math.floor(Math.abs(offsetMinutes) / 60);
  const minutes = Math.abs(offsetMinutes) % 60;

  return (
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}` +
    `T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}` +
    `${sign}${pad(hours)}:${pad(minutes)}`
  );
}
