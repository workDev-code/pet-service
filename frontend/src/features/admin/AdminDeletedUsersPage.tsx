import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query';
import { RotateCcw } from 'lucide-react';
import { queryClient } from '@/app/queryClient';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { translateError, useI18n } from '@/i18n';
import { DataTable } from '../../shared/components/DataTable';
import { PageHeader } from '../../shared/components/PageHeader';
import { Pagination } from '../../shared/components/Pagination';
import { useClampPage, usePagination } from '../../shared/hooks/usePagination';
import { listDeletedAdminUsers, restoreAdminUser } from './adminUsersApi';

const DELETED_USERS_PAGE_SIZE = 10;

export function AdminDeletedUsersPage() {
  const { t, locale } = useI18n();
  const queryKey = ['admin-users', 'deleted'];
  const { page, setPage } = usePagination();
  const { data: pageData, isLoading, error: loadError } = useQuery({
    queryKey: [...queryKey, { page, size: DELETED_USERS_PAGE_SIZE }],
    queryFn: () => listDeletedAdminUsers({ page, size: DELETED_USERS_PAGE_SIZE }),
    placeholderData: keepPreviousData,
  });
  useClampPage(page, pageData?.totalPages, setPage);
  const users = pageData?.content ?? [];
  const totalUsers = pageData?.totalElements ?? 0;
  const restoreMutation = useMutation({
    mutationFn: restoreAdminUser,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey });
      queryClient.invalidateQueries({ queryKey: ['admin-users', 'CUSTOMER'] });
      queryClient.invalidateQueries({ queryKey: ['admin-users', 'STAFF'] });
      queryClient.invalidateQueries({ queryKey: ['staff'] });
    },
  });

  function roleLabel(role: string) {
    if (role === 'CUSTOMER') return t('auth.roleCustomer');
    if (role === 'STAFF') return t('auth.roleStaff');
    return role;
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('deletedUsers.title')} description={t('deletedUsers.description')} />

      {restoreMutation.error ? (
        <div className="rounded-lg border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive">
          {translateError(restoreMutation.error, t, 'deletedUsers.restoreError')}
        </div>
      ) : null}

      <Card className="gap-0 py-0">
        <CardHeader className="border-b px-5 py-4">
          <CardTitle>{t('deletedUsers.listTitle')}</CardTitle>
          <CardDescription>
            {totalUsers === 1
              ? t('deletedUsers.countOne', { count: totalUsers })
              : t('deletedUsers.countMany', { count: totalUsers })}
          </CardDescription>
        </CardHeader>
        <CardContent className="p-0">
          {isLoading ? (
            <p className="px-5 py-6 text-sm text-muted-foreground">{t('common.loading')}</p>
          ) : loadError ? (
            <p className="px-5 py-6 text-sm text-destructive">{translateError(loadError, t, 'deletedUsers.loadError')}</p>
          ) : (
            <>
            <DataTable
              data={users}
              emptyText={t('deletedUsers.empty')}
              columns={[
                {
                  key: 'name',
                  header: t('deletedUsers.colName'),
                  render: (row) => (
                    <div>
                      <p className="font-medium">{row.fullName}</p>
                      <p className="text-xs text-muted-foreground">{row.email}</p>
                    </div>
                  ),
                },
                {
                  key: 'role',
                  header: t('deletedUsers.colRole'),
                  render: (row) => <Badge variant="secondary">{roleLabel(row.role)}</Badge>,
                },
                {
                  key: 'deleted',
                  header: t('deletedUsers.colDeleted'),
                  render: (row) => new Date(row.deletedAt).toLocaleString(locale),
                },
                {
                  key: 'actions',
                  header: t('common.actions'),
                  render: (row) => (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={restoreMutation.isPending}
                      title={t('deletedUsers.restoreTitle', { name: row.fullName })}
                      aria-label={t('deletedUsers.restoreTitle', { name: row.fullName })}
                      onClick={() => restoreMutation.mutate(row.id)}
                    >
                      <RotateCcw /> {t('deletedUsers.restore')}
                    </Button>
                  ),
                },
              ]}
            />
            <Pagination
              page={page}
              totalPages={pageData?.totalPages ?? 0}
              totalElements={totalUsers}
              size={DELETED_USERS_PAGE_SIZE}
              onPageChange={setPage}
            />
            </>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
