import { ComponentProps } from 'react';
import { Button as UiButton } from '@/components/ui/button';
import { cn } from '@/lib/utils';

type UiVariant = ComponentProps<typeof UiButton>['variant'];

type Props = Omit<ComponentProps<typeof UiButton>, 'variant'> & {
  variant?: 'primary' | 'secondary' | 'danger' | NonNullable<UiVariant>;
};

const VARIANT_MAP: Record<'primary' | 'secondary' | 'danger', NonNullable<UiVariant>> = {
  primary: 'default',
  secondary: 'outline',
  danger: 'destructive',
};

export function Button({ className, variant = 'primary', ...props }: Props) {
  const mapped = variant === 'primary' || variant === 'secondary' || variant === 'danger'
    ? VARIANT_MAP[variant]
    : (variant as UiVariant);

  return <UiButton className={cn(className)} variant={mapped} {...props} />;
}
