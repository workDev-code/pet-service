import { ChevronLeft, ChevronRight } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { getPageNumbers } from '@/lib/utils';
import { useI18n } from '@/i18n';

interface Props {
  /** Zero-based current page index. */
  page: number;
  totalPages: number;
  totalElements: number;
  size: number;
  onPageChange: (page: number) => void;
  disabled?: boolean;
}

export function Pagination({ page, totalPages, totalElements, size, onPageChange, disabled }: Props) {
  const { t } = useI18n();

  if (totalPages <= 1) {
    return null;
  }

  const currentPage = page + 1;
  const pages = getPageNumbers(currentPage, totalPages);
  const from = totalElements === 0 ? 0 : page * size + 1;
  const to = Math.min((page + 1) * size, totalElements);

  return (
    <div className="flex flex-col gap-3 border-t p-4 sm:flex-row sm:items-center sm:justify-between">
      <p className="text-xs text-muted-foreground">
        {t('common.pagination.range', { from, to, total: totalElements })}
      </p>
      <nav className="flex flex-wrap items-center gap-1" aria-label={t('common.pagination.label')}>
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={disabled || page <= 0}
          onClick={() => onPageChange(page - 1)}
        >
          <ChevronLeft /> {t('common.pagination.previous')}
        </Button>
        {pages.map((item, index) =>
          item === '...' ? (
            <span key={'ellipsis-' + index} className="px-1 text-sm text-muted-foreground" aria-hidden="true">
              …
            </span>
          ) : (
            <Button
              key={item}
              type="button"
              size="sm"
              variant={item === currentPage ? 'default' : 'outline'}
              aria-current={item === currentPage ? 'page' : undefined}
              disabled={disabled}
              onClick={() => onPageChange(item - 1)}
            >
              {item}
            </Button>
          ),
        )}
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={disabled || page >= totalPages - 1}
          onClick={() => onPageChange(page + 1)}
        >
          {t('common.pagination.next')} <ChevronRight />
        </Button>
      </nav>
    </div>
  );
}
