import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { AxiosError } from 'axios';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import { translateError, useI18n } from '@/i18n';
import { Input } from '../../shared/components/Input';
import { AuthResponse } from '../../shared/types/domain';
import { getRoleHomePath } from '../../shared/utils/roleHome';
import { AuthShell } from './AuthShell';
import { login, resendVerification } from './authApi';

type FormValues = {
  email: string;
  password: string;
};

type LoginLocationState = {
  from?: {
    pathname?: string;
  };
};

export function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { t } = useI18n();
  const schema = z.object({
    email: z.string().email(t('validation.emailInvalid')),
    password: z.string().min(1, t('validation.passwordRequired')),
  });
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { email: 'customer@example.com', password: 'Password123!' },
  });
  const mutation = useMutation({
    mutationFn: login,
    onSuccess: (auth: AuthResponse) => {
      queryClient.setQueryData(['me'], auth.user);
      queryClient.removeQueries({ queryKey: ['bookings'] });

      const state = location.state as LoginLocationState | null;
      const returnPath = state?.from?.pathname;
      navigate(returnPath ?? getRoleHomePath(auth.user.role), { replace: true });
    },
  });
  const resendMutation = useMutation({
    mutationFn: resendVerification,
  });

  const errorCode =
    mutation.error instanceof AxiosError
      ? (mutation.error.response?.data as { code?: string } | undefined)?.code
      : undefined;
  const emailNotVerified = errorCode === 'EMAIL_NOT_VERIFIED';

  function handleResend() {
    const email = form.getValues('email');
    if (email) {
      resendMutation.mutate(email);
    }
  }

  return (
    <AuthShell title={t('auth.loginTitle')}>
      <form className="grid gap-4" onSubmit={form.handleSubmit((values) => mutation.mutate(values))}>
        <Input label={t('auth.email')} type="email" placeholder={t('auth.emailPlaceholder')} error={form.formState.errors.email?.message} {...form.register('email')} />
        <div className="grid gap-2">
          <Input label={t('auth.password')} type="password" placeholder="••••••••" error={form.formState.errors.password?.message} {...form.register('password')} />
          <div className="flex justify-end">
            <Link className="text-xs font-medium text-muted-foreground underline-offset-4 hover:text-foreground hover:underline" to="/forgot-password">
              {t('auth.forgotPassword')}
            </Link>
          </div>
        </div>
        {mutation.error ? (
          <div className="rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive">
            <p>{translateError(mutation.error, t, 'auth.loginFailed')}</p>
            {emailNotVerified ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="mt-2"
                onClick={handleResend}
                disabled={resendMutation.isPending}
              >
                {resendMutation.isPending ? t('auth.resendingVerification') : t('auth.resendVerification')}
              </Button>
            ) : null}
          </div>
        ) : null}
        {resendMutation.isSuccess ? (
          <div className="rounded-md border bg-muted/50 px-3 py-2 text-sm text-muted-foreground">
            {t('auth.verificationResent')}
          </div>
        ) : null}
        {resendMutation.error ? (
          <div className="rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive">
            {translateError(resendMutation.error, t, 'auth.resendFailed')}
          </div>
        ) : null}
        <Button type="submit" className="w-full" disabled={mutation.isPending}>
          {mutation.isPending ? t('auth.signingIn') : t('auth.signIn')}
        </Button>
        <p className="text-center text-sm text-muted-foreground">
          {t('auth.newCustomer')}{' '}
          <Link className="font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/register">
            {t('auth.createAccountLink')}
          </Link>
        </p>
      </form>
      <div className="mt-5 rounded-lg border bg-muted/40 px-3 py-2.5 text-xs text-muted-foreground">
        <p className="font-medium text-foreground">{t('auth.sampleAccounts')} <code className="rounded bg-muted px-1 py-0.5">Password123!</code></p>
        <p className="mt-1">customer@example.com · staff@example.com · admin@example.com</p>
      </div>
    </AuthShell>
  );
}
