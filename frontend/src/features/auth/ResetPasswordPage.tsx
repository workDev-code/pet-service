import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Link, useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import { Button } from '@/components/ui/button';
import { translateError, useI18n } from '@/i18n';
import { Input } from '../../shared/components/Input';
import { AuthShell } from './AuthShell';
import { resetPassword } from './authApi';

type FormValues = {
  password: string;
  confirmPassword: string;
};

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const { t } = useI18n();
  const schema = z
    .object({
      password: z.string().min(8, t('validation.passwordMin8')),
      confirmPassword: z.string().min(1, t('validation.passwordRequired')),
    })
    .refine((values) => values.password === values.confirmPassword, {
      message: t('auth.passwordsDoNotMatch'),
      path: ['confirmPassword'],
    });
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
  });
  const mutation = useMutation({
    mutationFn: (values: FormValues) => resetPassword(token ?? '', values.password),
  });

  return (
    <AuthShell title={t('auth.resetPasswordTitle')}>
      {!token ? (
        <div className="grid gap-4 text-center">
          <p className="text-sm text-destructive">{t('auth.invalidResetLink')}</p>
          <Link className="text-sm font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/forgot-password">
            {t('auth.forgotPassword')}
          </Link>
        </div>
      ) : mutation.isSuccess ? (
        <div className="grid gap-4 text-center">
          <p className="text-sm text-muted-foreground">{t('auth.passwordResetSuccess')}</p>
          <Link className="text-sm font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/login">
            {t('auth.backToLogin')}
          </Link>
        </div>
      ) : (
        <form className="grid gap-4" onSubmit={form.handleSubmit((values) => mutation.mutate(values))}>
          <Input label={t('auth.newPassword')} type="password" placeholder={t('auth.passwordMinPlaceholder')} error={form.formState.errors.password?.message} {...form.register('password')} />
          <Input label={t('auth.confirmPassword')} type="password" placeholder={t('auth.passwordMinPlaceholder')} error={form.formState.errors.confirmPassword?.message} {...form.register('confirmPassword')} />
          {mutation.error ? (
            <div className="rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive">
              {translateError(mutation.error, t, 'auth.resetFailed')}
            </div>
          ) : null}
          <Button type="submit" className="w-full" disabled={mutation.isPending}>
            {mutation.isPending ? t('auth.resettingPassword') : t('auth.resetPassword')}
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
