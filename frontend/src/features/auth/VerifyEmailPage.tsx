import { useMutation, useQuery } from '@tanstack/react-query';
import { zodResolver } from '@hookform/resolvers/zod';
import { CheckCircle2, MailWarning } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { Link, useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import { Button } from '@/components/ui/button';
import { translateError, useI18n } from '@/i18n';
import { Input } from '../../shared/components/Input';
import { AuthShell } from './AuthShell';
import { resendVerification, verifyEmail } from './authApi';

type FormValues = {
  email: string;
};

export function VerifyEmailPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const { t } = useI18n();
  const verification = useQuery({
    queryKey: ['verify-email', token],
    queryFn: () => verifyEmail(token ?? ''),
    enabled: Boolean(token),
    retry: false,
    staleTime: Infinity,
    gcTime: 0,
  });
  const schema = z.object({
    email: z.string().email(t('validation.emailInvalid')),
  });
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
  });
  const resendMutation = useMutation({
    mutationFn: (values: FormValues) => resendVerification(values.email),
  });

  const verified = verification.isSuccess;
  const verifying = Boolean(token) && verification.isPending;
  const failed = !token || verification.isError;

  return (
    <AuthShell title={t('auth.verifyEmailTitle')}>
      <div className="grid gap-4">
        {verifying ? (
          <p className="text-center text-sm text-muted-foreground">{t('auth.verifyingEmail')}</p>
        ) : null}
        {verified ? (
          <div className="grid gap-3 text-center">
            <CheckCircle2 className="mx-auto size-10 text-primary" />
            <p className="text-sm text-muted-foreground">{t('auth.emailVerified')}</p>
            <Link className="text-sm font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/login">
              {t('auth.backToLogin')}
            </Link>
          </div>
        ) : null}
        {failed ? (
          <div className="grid gap-3 text-center">
            <MailWarning className="mx-auto size-10 text-muted-foreground" />
            <p className="text-sm text-destructive">{t('auth.verificationFailed')}</p>
            <p className="text-sm text-muted-foreground">{t('auth.resendVerificationDescription')}</p>
          </div>
        ) : null}
        {!verified ? (
          <form className="grid gap-4 border-t pt-4" onSubmit={form.handleSubmit((values) => resendMutation.mutate(values))}>
            <Input label={t('auth.email')} type="email" placeholder={t('auth.emailPlaceholder')} error={form.formState.errors.email?.message} {...form.register('email')} />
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
            <Button type="submit" variant="outline" className="w-full" disabled={resendMutation.isPending}>
              {resendMutation.isPending ? t('auth.resendingVerification') : t('auth.resendVerification')}
            </Button>
            <Link className="text-center text-sm text-muted-foreground underline underline-offset-4 hover:text-foreground" to="/login">
              {t('auth.backToLogin')}
            </Link>
          </form>
        ) : null}
      </div>
    </AuthShell>
  );
}
