import { forwardRef, InputHTMLAttributes } from 'react';
import type { FieldError } from 'react-hook-form';
import { Input as UiInput } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { cn } from '@/lib/utils';

type InputError = string | FieldError | undefined;

export type InputProps = InputHTMLAttributes<HTMLInputElement> & {
  label: string;
  error?: InputError;
};

function getErrorMessage(error: InputError) {
  if (!error) {
    return undefined;
  }

  if (typeof error === 'string') {
    return error;
  }

  return error.message;
}

export const Input = forwardRef<HTMLInputElement, InputProps>(function Input(
  { label, error, className, id, ...props },
  ref,
) {
  const errorMessage = getErrorMessage(error);
  const inputId = id ?? props.name;

  return (
    <div className="grid gap-2">
      <Label htmlFor={inputId} className={cn(errorMessage && 'text-destructive')}>{label}</Label>
      <UiInput
        id={inputId}
        aria-invalid={Boolean(errorMessage)}
        className={cn(className)}
        ref={ref}
        {...props}
      />
      {errorMessage ? <p className="text-xs text-destructive">{errorMessage}</p> : null}
    </div>
  );
});

Input.displayName = 'Input';
