import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery } from '@tanstack/react-query';
import { CalendarPlus } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { queryClient } from '@/app/queryClient';
import { translateError, useI18n } from '@/i18n';
import { TranslationKey } from '@/i18n/translations';
import { Input } from '../../shared/components/Input';
import { Select } from '../../shared/components/Select';
import { formatCurrency, formatDateTime, formatDurationMinutes, formatTime } from '../../shared/utils/format';
import { SlotUnavailableReason } from '../../shared/types/domain';
import { listPetOptions } from '../pets/petsApi';
import { BookingScheduleTimeline } from './BookingSchedule';
import { createBooking, getAvailability } from './bookingsApi';
import { markOwnBookingChange } from './useBookingEvents';
import { listServices } from './servicesApi';

const SLOT_REASON_KEYS: Record<SlotUnavailableReason, TranslationKey> = {
  PAST: 'availability.reason.PAST',
  PET_BUSY: 'availability.reason.PET_BUSY',
  SERVICE_BUSY: 'availability.reason.SERVICE_BUSY',
  STAFF_BUSY: 'availability.reason.STAFF_BUSY',
};

type FormValues = {
  petId: number;
  serviceId: number;
  scheduledAt: string;
  address: string;
  notes?: string;
};

function toDateInputValue(date: Date) {
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function defaultBookingDate() {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  return toDateInputValue(date);
}

export function CreateBookingPage() {
  const navigate = useNavigate();
  const { t, locale } = useI18n();
  const [bookingDate, setBookingDate] = useState(defaultBookingDate());
  const today = toDateInputValue(new Date());
  const schema = z.object({
    petId: z.number({ required_error: t('validation.petRequired') }).min(1, t('validation.petRequired')),
    serviceId: z.number({ required_error: t('validation.serviceRequired') }).min(1, t('validation.serviceRequired')),
    scheduledAt: z.string().min(1, t('validation.scheduledAtRequired')),
    address: z.string().min(5, t('validation.addressMin')),
    notes: z.string().optional(),
  });
  const { data: pets = [], isLoading: isLoadingPets } = useQuery({ queryKey: ['pets', 'options'], queryFn: listPetOptions });
  const { data: services = [] } = useQuery({ queryKey: ['services'], queryFn: listServices });
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      scheduledAt: '',
      address: '',
      notes: '',
    },
  });
  const selectedPetId = form.watch('petId');
  const selectedServiceId = form.watch('serviceId');
  const scheduledAt = form.watch('scheduledAt');
  const selectedService = services.find((service) => service.id === selectedServiceId);

  const availabilityQuery = useQuery({
    queryKey: ['availability', selectedPetId, selectedServiceId, bookingDate],
    queryFn: () => getAvailability({
      date: bookingDate,
      petId: selectedPetId,
      serviceId: selectedServiceId,
    }),
    enabled: Boolean(selectedPetId && selectedServiceId && bookingDate),
  });

  useEffect(() => {
    form.setValue('scheduledAt', '');
  }, [form, selectedPetId, selectedServiceId, bookingDate]);

  const mutation = useMutation({
    mutationFn: (values: FormValues) => createBooking(values),
    onSuccess: (booking) => {
      markOwnBookingChange(booking.id);
      queryClient.invalidateQueries({ queryKey: ['bookings'] });
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
      navigate('/bookings/' + booking.id);
    },
  });

  const previewStart = scheduledAt ? new Date(scheduledAt) : null;
  const schedulePreview = selectedService && previewStart && Number.isFinite(previewStart.getTime()) ? {
    scheduledAt: previewStart.toISOString(),
    scheduledEndAt: new Date(previewStart.getTime() + selectedService.durationMinutes * 60_000).toISOString(),
    durationMinutes: selectedService.durationMinutes,
  } : null;
  const slots = availabilityQuery.data?.slots ?? [];
  const hasChosenTime = Boolean(scheduledAt);

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="space-y-1">
        <h1 className="text-2xl font-semibold tracking-tight">{t('createBooking.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('createBooking.subtitle')}</p>
      </div>

      {!isLoadingPets && pets.length === 0 ? (
        <div className="rounded-lg border border-amber-300/60 bg-amber-50 px-4 py-3 text-sm text-amber-900 dark:border-amber-500/30 dark:bg-amber-500/10 dark:text-amber-300">
          <p className="font-medium">{t('createBooking.addPetFirst')}</p>
          <Link className="mt-1 inline-flex font-medium underline underline-offset-4" to="/pets">
            {t('createBooking.goToPets')}
          </Link>
        </div>
      ) : null}

      <Card className="gap-0 py-0">
        <CardHeader className="border-b px-6 py-5">
          <CardTitle>{t('createBooking.details')}</CardTitle>
          <CardDescription>{t('createBooking.detailsDesc')}</CardDescription>
        </CardHeader>
        <form onSubmit={form.handleSubmit((values) => mutation.mutate(values))}>
          <CardContent className="grid gap-4 px-6 py-5 sm:grid-cols-2">
            <Select
              label={t('bookings.colPet')}
              defaultValue=""
              error={form.formState.errors.petId?.message}
              {...form.register('petId', { setValueAs: (value) => value === '' ? undefined : Number(value) })}
            >
              <option value="">{t('createBooking.selectPet')}</option>
              {pets.map((pet) => <option key={pet.id} value={pet.id}>{pet.name} · {pet.species}</option>)}
            </Select>
            <Select
              label={t('bookings.colService')}
              defaultValue=""
              error={form.formState.errors.serviceId?.message}
              {...form.register('serviceId', { setValueAs: (value) => value === '' ? undefined : Number(value) })}
            >
              <option value="">{t('createBooking.selectService')}</option>
              {services.map((service) => (
                <option key={service.id} value={service.id}>
                  {service.name} · {formatCurrency(service.price, locale)} · {formatDurationMinutes(service.durationMinutes, t)}
                </option>
              ))}
            </Select>

            <div className="grid gap-4 sm:col-span-2">
              <Input
                label={t('createBooking.date')}
                type="date"
                min={today}
                value={bookingDate}
                onChange={(event) => setBookingDate(event.target.value)}
              />
              <input type="hidden" {...form.register('scheduledAt')} />
              <div className="space-y-2">
                <p className="text-sm font-medium">{t('createBooking.availableSlots')}</p>
                {!selectedPetId || !selectedServiceId ? (
                  <p className="text-xs text-muted-foreground">{t('createBooking.selectForSlots')}</p>
                ) : availabilityQuery.isLoading ? (
                  <p className="text-xs text-muted-foreground">{t('createBooking.checkingSlots')}</p>
                ) : availabilityQuery.error ? (
                  <p className="text-xs text-destructive">{translateError(availabilityQuery.error, t, 'availability.loadError')}</p>
                ) : slots.length === 0 ? (
                  <p className="text-xs text-muted-foreground">{t('availability.noSlots')}</p>
                ) : (
                  <>
                    <div className="grid grid-cols-3 gap-2 sm:grid-cols-5">
                      {slots.map((slot) => {
                        const selected = scheduledAt === slot.startAt;
                        return (
                          <Button
                            key={slot.startAt}
                            type="button"
                            size="sm"
                            variant={selected ? 'default' : 'outline'}
                            disabled={!slot.available}
                            title={slot.available ? formatDateTime(slot.startAt, locale) : t(SLOT_REASON_KEYS[slot.reason ?? 'PAST'])}
                            aria-pressed={selected}
                            onClick={() => form.setValue('scheduledAt', slot.startAt, { shouldValidate: true })}
                          >
                            {formatTime(slot.startAt, locale)}
                          </Button>
                        );
                      })}
                    </div>
                    <p className="text-xs text-muted-foreground">{t('availability.slotsHelp')}</p>
                  </>
                )}
                {form.formState.errors.scheduledAt?.message ? (
                  <p className="text-xs text-destructive">{form.formState.errors.scheduledAt.message}</p>
                ) : null}
                {hasChosenTime ? (
                  <p className="rounded-md bg-muted px-3 py-2 text-sm">
                    {t('createBooking.selectedTime', { time: formatDateTime(scheduledAt, locale) })}
                  </p>
                ) : null}
              </div>
            </div>

            <Input label={t('createBooking.address')} placeholder={t('createBooking.addressPlaceholder')} error={form.formState.errors.address?.message} {...form.register('address')} />
            <div className="sm:col-span-2">
              <Input label={t('createBooking.notes')} placeholder={t('createBooking.notesPlaceholder')} error={form.formState.errors.notes?.message} {...form.register('notes')} />
            </div>
            {schedulePreview ? (
              <div className="sm:col-span-2">
                <p className="mb-2 text-xs font-medium uppercase tracking-wide text-muted-foreground">{t('createBooking.schedulePreview')}</p>
                <BookingScheduleTimeline booking={schedulePreview} />
              </div>
            ) : null}
            {mutation.error ? (
              <p className="text-sm text-destructive sm:col-span-2">{translateError(mutation.error, t, 'createBooking.error')}</p>
            ) : null}
          </CardContent>
          <CardFooter className="flex items-center justify-between gap-2 border-t px-6 py-4">
            <p className="text-xs text-muted-foreground">{t('createBooking.workingHours')}</p>
            <Button type="submit" disabled={mutation.isPending || pets.length === 0}>
              <CalendarPlus /> {mutation.isPending ? t('createBooking.creating') : t('createBooking.submit')}
            </Button>
          </CardFooter>
        </form>
      </Card>
    </div>
  );
}
