import { ReactNode } from 'react';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { cn } from '@/lib/utils';
import { useI18n } from '@/i18n';

export interface Column<T> {
  key: string;
  header: string;
  render: (row: T) => ReactNode;
  className?: string;
}

interface Props<T> {
  columns: Column<T>[];
  data: T[];
  emptyText?: string;
}

export function DataTable<T>({ columns, data, emptyText }: Props<T>) {
  const { t } = useI18n();
  const emptyLabel = emptyText ?? t('common.noRecords');
  return (
    <Table>
      <TableHeader>
        <TableRow className="hover:bg-transparent">
          {columns.map((column) => (
            <TableHead key={column.key} className={cn('text-xs font-semibold uppercase tracking-wide text-muted-foreground', column.className)}>
              {column.header}
            </TableHead>
          ))}
        </TableRow>
      </TableHeader>
      <TableBody>
        {data.length === 0 ? (
          <TableRow>
            <TableCell colSpan={columns.length} className="h-32 text-center text-muted-foreground">
              {emptyLabel}
            </TableCell>
          </TableRow>
        ) : (
          data.map((row, index) => {
            const rowId = (row as { id?: string | number }).id;
            return (
              <TableRow key={rowId ?? index}>
                {columns.map((column) => (
                  <TableCell key={column.key} className={cn('py-3', column.className)}>
                    {column.render(row)}
                  </TableCell>
                ))}
              </TableRow>
            );
          })
        )}
      </TableBody>
    </Table>
  );
}
