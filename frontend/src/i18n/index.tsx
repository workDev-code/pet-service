/* eslint-disable react-refresh/only-export-components */
import { createContext, ReactNode, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { AxiosError } from 'axios';
import { en, TranslationKey, vi } from './translations';

export type Language = 'en' | 'vi';

const STORAGE_KEY = 'pet-service-language';

type TranslateParams = Record<string, string | number>;

type I18nContextValue = {
  language: Language;
  setLanguage: (language: Language) => void;
  toggleLanguage: () => void;
  t: (key: TranslationKey, params?: TranslateParams) => string;
  locale: string;
};

const DICTIONARIES: Record<Language, Record<TranslationKey, string>> = { en, vi };

function getInitialLanguage(): Language {
  if (typeof window === 'undefined') {
    return 'en';
  }
  const stored = window.localStorage.getItem(STORAGE_KEY);
  if (stored === 'en' || stored === 'vi') {
    return stored;
  }
  return window.navigator.language?.toLowerCase().startsWith('vi') ? 'vi' : 'en';
}

const I18nContext = createContext<I18nContextValue | null>(null);

function interpolate(template: string, params?: TranslateParams) {
  if (!params) {
    return template;
  }
  return template.replace(/\{(\w+)\}/g, (match, name: string) =>
    params[name] !== undefined ? String(params[name]) : match,
  );
}

export function LanguageProvider({ children }: { children: ReactNode }) {
  const [language, setLanguageState] = useState<Language>(getInitialLanguage);

  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEY, language);
    document.documentElement.lang = language;
  }, [language]);

  const setLanguage = useCallback((next: Language) => setLanguageState(next), []);
  const toggleLanguage = useCallback(
    () => setLanguageState((current) => (current === 'en' ? 'vi' : 'en')),
    [],
  );

  const t = useCallback(
    (key: TranslationKey, params?: TranslateParams) =>
      interpolate(DICTIONARIES[language][key] ?? DICTIONARIES.en[key] ?? key, params),
    [language],
  );

  const value = useMemo(
    () => ({ language, setLanguage, toggleLanguage, t, locale: language === 'vi' ? 'vi-VN' : 'en-US' }),
    [language, setLanguage, toggleLanguage, t],
  );

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n() {
  const context = useContext(I18nContext);
  if (!context) {
    throw new Error('useI18n must be used within a LanguageProvider');
  }
  return context;
}

// ---------- Backend error translation ----------

const CODE_TO_KEY: Record<string, TranslationKey> = {
  BAD_REQUEST: 'api.badRequest',
  UNAUTHORIZED: 'api.unauthorized',
  FORBIDDEN: 'api.forbidden',
  NOT_FOUND: 'api.notFound',
  RESOURCE_NOT_FOUND: 'api.notFound',
  VALIDATION_FAILED: 'api.validationFailed',
  INVALID_REQUEST_BODY: 'api.invalidBody',
  INVALID_UPLOAD_REQUEST: 'api.invalidUpload',
  UPLOAD_TOO_LARGE: 'api.uploadTooLarge',
  DUPLICATE_PET_SLOT: 'api.duplicatePetSlot',
  DUPLICATE_SERVICE_SLOT: 'api.duplicateServiceSlot',
  DUPLICATE_STAFF_SLOT: 'api.duplicateStaffSlot',
  INVALID_SCHEDULED_AT: 'api.invalidScheduledAt',
  SERVICE_NOT_FOUND: 'api.serviceNotFound',
  PET_NOT_FOUND: 'api.petNotFound',
  DATA_INTEGRITY_CONFLICT: 'api.dataIntegrityConflict',
  CONCURRENT_BOOKING_UPDATE: 'api.concurrentBookingUpdate',
  UNEXPECTED_ERROR: 'api.unexpectedError',
  TOO_MANY_REQUESTS: 'api.tooManyRequests',
  EMAIL_NOT_VERIFIED: 'api.emailNotVerified',
  INVALID_REFRESH_TOKEN: 'api.invalidRefreshToken',
  REFRESH_TOKEN_EXPIRED: 'api.refreshTokenExpired',
  INVALID_RESET_TOKEN: 'api.invalidResetToken',
  INVALID_VERIFICATION_TOKEN: 'api.invalidVerificationToken',
};

const MESSAGE_TO_KEY: Record<string, TranslationKey> = {
  'Admin users cannot self-register': 'api.adminSelfRegister',
  'Admins can only complete or cancel bookings': 'api.adminOnlyCompleteCancel',
  'Admins can only manage customers and staff': 'api.adminManageOnly',
  'Booking is already completed or cancelled': 'api.bookingAlreadyFinal',
  'Booking is not visible to this user': 'api.bookingNotVisible',
  'Booking not found': 'api.bookingNotFound',
  'Bookings are allowed only from 08:00 to 17:00': 'api.workingHours',
  'Cannot assign a completed or cancelled booking': 'api.cannotAssignClosed',
  "Cannot book for another customer's pet": 'api.cannotBookOtherPet',
  'Cannot delete a staff member assigned to active bookings': 'api.cannotDeleteAssignedStaff',
  'Cannot hard delete a pet that already has bookings': 'api.cannotHardDeletePet',
  "Cannot manage another customer's pet": 'api.cannotManageOtherPet',
  'Could not store pet photo': 'api.couldNotStorePhoto',
  'Customer not found': 'api.customerNotFound',
  'Customers can only cancel their own bookings': 'api.customerCancelOnly',
  'Deleted user not found': 'api.deletedUserNotFound',
  'Email already registered': 'api.emailAlreadyRegistered',
  'Email is already in use': 'api.emailInUse',
  'Invalid email or password': 'api.invalidCredentials',
  'Only JPG, PNG, and WebP pet photos are supported': 'api.photoType',
  'Only admins can assign staff': 'api.onlyAdminsAssign',
  'Only admins can delete bookings': 'api.onlyAdminsDeleteBookings',
  'Only customers can create bookings': 'api.onlyCustomersCreate',
  'Only customers can manage pets': 'api.onlyCustomersManagePets',
  'Owner not found': 'api.ownerNotFound',
  'Photo file is required': 'api.photoRequired',
  'Service is inactive': 'api.serviceInactive',
  'Service must finish within working hours': 'api.serviceMustFit',
  'Staff can only complete or cancel assigned bookings': 'api.staffOnlyCompleteCancel',
  'Staff can only update assigned bookings': 'api.staffOnlyUpdateAssigned',
  'Staff user not found': 'api.staffNotFound',
  'User not found': 'api.userNotFound',
  'Active service not found': 'api.serviceNotFound',
  'Pet already has a booking at this scheduled time': 'api.duplicatePetSlot',
  'Service already has a booking at this scheduled time': 'api.duplicateServiceSlot',
  'Staff already has a booking at this scheduled time': 'api.duplicateStaffSlot',
  'Too many login attempts. Please try again later.': 'api.tooManyRequests',
  'Email is not verified': 'api.emailNotVerified',
  'Invalid refresh token': 'api.invalidRefreshToken',
  'Refresh token has already been used': 'api.invalidRefreshToken',
  'Refresh token has expired': 'api.refreshTokenExpired',
  'Password reset link is invalid or expired': 'api.invalidResetToken',
  'Email verification link is invalid or expired': 'api.invalidVerificationToken',
  'Pet is required to check availability': 'api.petRequiredForAvailability',
  "Cannot check availability for another customer's pet": 'api.cannotCheckOtherPetAvailability',
  'Customers cannot check staff availability': 'api.customersCannotCheckStaff',
  'Staff can only check their own availability': 'api.staffOwnAvailabilityOnly',
};

/**
 * Translates an API/Axios error into the current UI language.
 * Falls back to a provided generic key or the backend message.
 */
export function translateError(
  error: unknown,
  t: (key: TranslationKey, params?: TranslateParams) => string,
  fallbackKey: TranslationKey,
): string {
  if (error instanceof AxiosError) {
    const data = error.response?.data as
      | { code?: string; message?: string; fieldErrors?: { message?: string }[] }
      | undefined;
    const fieldMessage = data?.fieldErrors?.[0]?.message;
    if (fieldMessage) {
      const key = MESSAGE_TO_KEY[fieldMessage];
      return key ? t(key) : fieldMessage;
    }
    if (data?.message) {
      const key = MESSAGE_TO_KEY[data.message];
      if (key) {
        return t(key);
      }
    }
    if (data?.code && CODE_TO_KEY[data.code]) {
      return t(CODE_TO_KEY[data.code]);
    }
    if (data?.message) {
      return data.message;
    }
  }
  return t(fallbackKey);
}
