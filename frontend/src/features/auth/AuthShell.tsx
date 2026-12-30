import { PawPrint } from 'lucide-react';
import { ReactNode } from 'react';
import { Card, CardContent } from '@/components/ui/card';
import { LanguageSwitch } from '@/components/language-switch';
import { useI18n } from '@/i18n';

export function AuthShell({ title, children }: { title: string; children: ReactNode }) {
  const { t } = useI18n();
  return (
    <div className="relative grid min-h-svh place-items-center overflow-hidden bg-muted/30 px-4 py-10">
      <div className="absolute top-4 right-4 z-10">
        <LanguageSwitch />
      </div>
      <div className="pointer-events-none absolute -top-40 -left-40 size-[28rem] rounded-full bg-primary/10 blur-3xl" />
      <div className="pointer-events-none absolute -right-40 -bottom-40 size-[28rem] rounded-full bg-primary/10 blur-3xl" />
      <div className="relative w-full max-w-md">
        <div className="mb-6 flex flex-col items-center gap-3 text-center">
          <div className="flex size-12 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-sm">
            <PawPrint className="size-6" />
          </div>
          <div className="space-y-1">
            <h1 className="text-2xl font-semibold tracking-tight">{t('app.name')}</h1>
            <p className="text-sm text-muted-foreground">{title}</p>
          </div>
        </div>
        <Card className="gap-0 py-0 shadow-md">
          <CardContent className="p-6">{children}</CardContent>
        </Card>
      </div>
    </div>
  );
}
