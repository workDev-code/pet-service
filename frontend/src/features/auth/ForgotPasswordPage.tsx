import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router-dom';
import { z } from 'zod';
import { Button } from '@/components/ui/button';
import { translateError, useI18n } from '@/i18n';
import { Input } from '../../shared/components/Input';
import { AuthShell } from './AuthShell';
import { forgotPassword } from './authApi';

type FormValues = {
  email: string;
};

export function ForgotPasswordPage() {
  const { t } = useI18n();
  const schema = z.object({
    email: z.string().email(t('validation.emailInvalid')),
  });
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
  });
  const mutation = useMutation({
    mutationFn: (values: FormValues) => forgotPassword(values.email),
  });

  return (
    <AuthShell title={t('auth.forgotPasswordTitle')}>
      {mutation.isSuccess ? (
        <div className="grid gap-4 text-center">
          <p className="text-sm text-muted-foreground">{t('auth.resetLinkSent')}</p>
          <Link className="text-sm font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/login">
            {t('auth.backToLogin')}
          </Link>
        </div>
      ) : (
        <form className="grid gap-4" onSubmit={form.handleSubmit((values) => mutation.mutate(values))}>
          <p className="text-sm text-muted-foreground">{t('auth.forgotPasswordDescription')}</p>
          <Input label={t('auth.email')} type="email" placeholder={t('auth.emailPlaceholder')} error={form.formState.errors.email?.message} {...form.register('email')} />
          {mutation.error ? (
            <div className="rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive">
              {translateError(mutation.error, t, 'auth.forgotPasswordFailed')}
            </div>
          ) : null}
          <Button type="submit" className="w-full" disabled={mutation.isPending}>
            {mutation.isPending ? t('auth.sendingResetLink') : t('auth.sendResetLink')}
          </Button>
          <p className="text-center text-sm text-muted-foreground">
            {t('auth.rememberPassword')}{' '}
            <Link className="font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/login">
              {t('auth.signInLink')}
            </Link>
          </p>
        </form>
      )}
    </AuthShell>
  );
}
