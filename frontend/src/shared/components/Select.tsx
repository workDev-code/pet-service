import { forwardRef, SelectHTMLAttributes } from 'react';
import type { FieldError } from 'react-hook-form';
import { ChevronDown } from 'lucide-react';
import { Label } from '@/components/ui/label';
import { cn } from '@/lib/utils';

type SelectError = string | FieldError | undefined;

export type SelectProps = SelectHTMLAttributes<HTMLSelectElement> & {
  label: string;
  error?: SelectError;
};

function getErrorMessage(error: SelectError) {
  if (!error) {
    return undefined;
  }

  if (typeof error === 'string') {
    return error;
  }

  return error.message;
}

export const Select = forwardRef<HTMLSelectElement, SelectProps>(function Select(
  { label, error, className, children, id, ...props },
  ref,
) {
  const errorMessage = getErrorMessage(error);
  const selectId = id ?? props.name;

  return (
    <div className="grid gap-2">
      <Label htmlFor={selectId} className={cn(errorMessage && 'text-destructive')}>{label}</Label>
      <div className="relative">
        <select
          id={selectId}
          aria-invalid={Boolean(errorMessage)}
          className={cn(
            'flex h-9 w-full appearance-none rounded-md border border-input bg-transparent px-3 py-1 text-sm shadow-xs transition-[color,box-shadow] outline-none focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-input/30',
            errorMessage && 'border-destructive ring-destructive/20',
            className,
          )}
          ref={ref}
          {...props}
        >
          {children}
        </select>
        <ChevronDown className="pointer-events-none absolute top-1/2 right-3 size-4 -translate-y-1/2 text-muted-foreground" />
      </div>
      {errorMessage ? <p className="text-xs text-destructive">{errorMessage}</p> : null}
    </div>
  );
});

Select.displayName = 'Select';
