import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation } from '@tanstack/react-query';
import { Mail } from 'lucide-react';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import { translateError, useI18n } from '@/i18n';
import { Input } from '../../shared/components/Input';
import { getRoleHomePath } from '../../shared/utils/roleHome';
import { AuthShell } from './AuthShell';
import { register, resendVerification } from './authApi';

type FormValues = {
  fullName: string;
  email: string;
  password: string;
};

export function RegisterPage() {
  const navigate = useNavigate();
  const { t } = useI18n();
  const [pendingEmail, setPendingEmail] = useState<string | null>(null);
  const schema = z.object({
    fullName: z.string().min(2, t('validation.fullNameMin')),
    email: z.string().email(t('validation.emailInvalid')),
    password: z.string().min(8, t('validation.passwordMin8')),
  });
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
  });
  const mutation = useMutation({
    mutationFn: register,
    onSuccess: (auth) => {
      if (auth.token) {
        queryClient.setQueryData(['me'], auth.user);
        navigate(getRoleHomePath(auth.user.role), { replace: true });
        return;
      }
      setPendingEmail(auth.user.email);
    },
  });
  const resendMutation = useMutation({
    mutationFn: resendVerification,
  });

  if (pendingEmail) {
    return (
      <AuthShell title={t('auth.checkEmailTitle')}>
        <div className="grid gap-4 text-center">
          <div className="mx-auto flex size-12 items-center justify-center rounded-full bg-primary/10 text-primary">
            <Mail className="size-6" />
          </div>
          <p className="text-sm text-muted-foreground">
            {t('auth.checkEmailDescription', { email: pendingEmail })}
          </p>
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
          <Button
            type="button"
            variant="outline"
            onClick={() => resendMutation.mutate(pendingEmail)}
            disabled={resendMutation.isPending}
          >
            {resendMutation.isPending ? t('auth.resendingVerification') : t('auth.resendVerification')}
          </Button>
          <Link className="text-sm font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/login">
            {t('auth.backToLogin')}
          </Link>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell title={t('auth.registerTitle')}>
      <form className="grid gap-4" onSubmit={form.handleSubmit((values) => mutation.mutate(values))}>
        <Input label={t('auth.fullName')} placeholder={t('auth.fullNamePlaceholder')} error={form.formState.errors.fullName?.message} {...form.register('fullName')} />
        <Input label={t('auth.email')} type="email" placeholder={t('auth.emailPlaceholder')} error={form.formState.errors.email?.message} {...form.register('email')} />
        <Input label={t('auth.password')} type="password" placeholder={t('auth.passwordMinPlaceholder')} error={form.formState.errors.password?.message} {...form.register('password')} />
        {mutation.error ? (
          <div className="rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive">
            {translateError(mutation.error, t, 'auth.registrationFailed')}
          </div>
        ) : null}
        <Button type="submit" className="w-full" disabled={mutation.isPending}>
          {mutation.isPending ? t('auth.creatingAccount') : t('auth.createAccount')}
        </Button>
        <p className="text-center text-sm text-muted-foreground">
          {t('auth.alreadyRegistered')}{' '}
          <Link className="font-medium text-foreground underline underline-offset-4 hover:text-primary" to="/login">
            {t('auth.signInLink')}
          </Link>
        </p>
      </form>
    </AuthShell>
  );
}
