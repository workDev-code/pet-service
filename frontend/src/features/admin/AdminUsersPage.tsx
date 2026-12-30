import { zodResolver } from '@hookform/resolvers/zod';
import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query';
import { Edit2, Trash2, X } from 'lucide-react';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { translateError, useI18n } from '@/i18n';
import { DataTable } from '../../shared/components/DataTable';
import { Input } from '../../shared/components/Input';
import { PageHeader } from '../../shared/components/PageHeader';
import { Pagination } from '../../shared/components/Pagination';
import { useClampPage, usePagination } from '../../shared/hooks/usePagination';
import { Role, UserResponse } from '../../shared/types/domain';
import { createAdminUser, deleteAdminUser, listAdminUsers, updateAdminUser } from './adminUsersApi';

const USERS_PAGE_SIZE = 10;

type FormValues = {
  fullName: string;
  email: string;
  password?: string;
};

const ROLE_CONFIG = {
  CUSTOMER: {
    titleKey: 'adminUsers.customersTitle',
    descKey: 'adminUsers.customersDesc',
    addKey: 'adminUsers.addCustomer',
    editKey: 'adminUsers.editCustomer',
    emptyKey: 'adminUsers.emptyCustomers',
  },
  STAFF: {
    titleKey: 'adminUsers.staffTitle',
    descKey: 'adminUsers.staffDesc',
    addKey: 'adminUsers.addStaff',
    editKey: 'adminUsers.editStaff',
    emptyKey: 'adminUsers.emptyStaff',
  },
} as const;

export function AdminUsersPage({ role }: { role: Extract<Role, 'CUSTOMER' | 'STAFF'> }) {
  const { t, locale } = useI18n();
  const [editingUser, setEditingUser] = useState<UserResponse | null>(null);
  const queryKey = ['admin-users', role];
  const { page, setPage } = usePagination();
  const { data: pageData, isLoading, error: loadError } = useQuery({
    queryKey: [...queryKey, { page, size: USERS_PAGE_SIZE }],
    queryFn: () => listAdminUsers(role, { page, size: USERS_PAGE_SIZE }),
    placeholderData: keepPreviousData,
  });
  useClampPage(page, pageData?.totalPages, setPage);
  const users = pageData?.content ?? [];
  const totalUsers = pageData?.totalElements ?? 0;
  const schema = z.object({
    fullName: z.string().min(1, t('validation.fullNameRequired')).max(120, t('validation.fullNameTooLong')),
    email: z.string().min(1, t('validation.emailRequired')).email(t('validation.emailInvalid')).max(160, t('validation.emailTooLong')),
    password: z.string().max(120, t('validation.passwordTooLong')).optional(),
  });
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { fullName: '', email: '', password: '' },
  });
  const createMutation = useMutation({
    mutationFn: createAdminUser,
    onSuccess: () => {
      clearForm();
      invalidateUsers();
    },
  });
  const updateMutation = useMutation({
    mutationFn: ({ id, values }: { id: number; values: FormValues }) => updateAdminUser(id, {
      fullName: values.fullName,
      email: values.email,
      password: values.password || undefined,
      role,
    }),
    onSuccess: () => {
      clearForm();
      invalidateUsers();
    },
  });
  const deleteMutation = useMutation({
    mutationFn: deleteAdminUser,
    onSuccess: invalidateUsers,
  });
  const saveError = createMutation.error || updateMutation.error;
  const isSaving = createMutation.isPending || updateMutation.isPending;
  const config = ROLE_CONFIG[role];
  const title = t(config.titleKey);

  function invalidateUsers() {
    queryClient.invalidateQueries({ queryKey });
    if (role === 'STAFF') {
      queryClient.invalidateQueries({ queryKey: ['staff'] });
    }
  }

  function clearForm() {
    setEditingUser(null);
    form.reset({ fullName: '', email: '', password: '' });
  }

  function startEdit(user: UserResponse) {
    setEditingUser(user);
    form.reset({ fullName: user.fullName, email: user.email, password: '' });
  }

  function handleDelete(user: UserResponse) {
    if (window.confirm(t('adminUsers.deleteConfirm', { name: user.fullName }))) {
      deleteMutation.mutate(user.id);
    }
  }

  function handleSubmit(values: FormValues) {
    if (editingUser) {
      updateMutation.mutate({ id: editingUser.id, values });
      return;
    }
    if (!values.password || values.password.length < 8) {
      form.setError('password', { message: t('validation.passwordMin8') });
      return;
    }
    createMutation.mutate({ ...values, password: values.password, role });
  }

  return (
    <div className="space-y-6">
      <PageHeader title={title} description={t(config.descKey)} />

      <div className="grid gap-6 lg:grid-cols-[380px_1fr]">
        <Card className="h-fit gap-0 py-0">
          <CardHeader className="border-b px-5 py-4">
            <CardTitle>{editingUser ? t(config.editKey) : t(config.addKey)}</CardTitle>
            <CardDescription>
              {editingUser ? t('adminUsers.editDesc') : t('adminUsers.addDesc')}
            </CardDescription>
          </CardHeader>
          <form onSubmit={form.handleSubmit(handleSubmit)}>
            <CardContent className="grid gap-4 px-5 py-4">
              <Input label={t('auth.fullName')} placeholder={t('adminUsers.fullNamePlaceholder')} error={form.formState.errors.fullName} {...form.register('fullName')} />
              <Input label={t('auth.email')} type="email" placeholder={t('adminUsers.emailPlaceholder')} error={form.formState.errors.email} {...form.register('email')} />
              <Input
                label={editingUser ? t('adminUsers.newPassword') : t('adminUsers.password')}
                type="password"
                placeholder={editingUser ? t('adminUsers.keepPassword') : t('adminUsers.passwordPlaceholder')}
                error={form.formState.errors.password}
                {...form.register('password')}
              />
              {saveError ? <p className="text-sm text-destructive">{translateError(saveError, t, 'adminUsers.saveError')}</p> : null}
            </CardContent>
            <CardFooter className="flex flex-wrap gap-2 border-t px-5 py-4">
              <Button type="submit" disabled={isSaving}>
                {isSaving ? t('common.saving') : editingUser ? t('common.saveChanges') : t(config.addKey)}
              </Button>
              {editingUser ? (
                <Button type="button" variant="outline" onClick={clearForm}>
                  <X /> {t('common.cancel')}
                </Button>
              ) : null}
            </CardFooter>
          </form>
        </Card>

        <Card className="gap-0 py-0">
          <CardHeader className="border-b px-5 py-4">
            <CardTitle>{t('adminUsers.listTitle', { title })}</CardTitle>
            <CardDescription>
              {totalUsers === 1
                ? t('adminUsers.countOne', { count: totalUsers })
                : t('adminUsers.countMany', { count: totalUsers })}
            </CardDescription>
          </CardHeader>
          <CardContent className="p-0">
            {deleteMutation.error ? (
              <p className="px-5 pt-4 text-sm text-destructive">{translateError(deleteMutation.error, t, 'adminUsers.saveError')}</p>
            ) : null}
            {isLoading ? (
              <p className="px-5 py-6 text-sm text-muted-foreground">{t('common.loading')}</p>
            ) : loadError ? (
              <p className="px-5 py-6 text-sm text-destructive">{translateError(loadError, t, 'adminUsers.loadError')}</p>
            ) : (
              <>
                <DataTable
                data={users}
                emptyText={t(config.emptyKey)}
                columns={[
                  {
                    key: 'name',
                    header: t('adminUsers.colName'),
                    render: (row) => (
                      <div>
                        <p className="font-medium">{row.fullName}</p>
                        <p className="text-xs text-muted-foreground">{row.email}</p>
                      </div>
                    ),
                  },
                  { key: 'email', header: t('adminUsers.colEmail'), render: (row) => row.email },
                  { key: 'created', header: t('adminUsers.colCreated'), render: (row) => new Date(row.createdAt).toLocaleDateString(locale) },
                  {
                    key: 'actions',
                    header: t('common.actions'),
                    render: (row) => (
                      <div className="flex gap-1.5">
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          title={t('adminUsers.editTitle', { name: row.fullName })}
                          aria-label={t('adminUsers.editTitle', { name: row.fullName })}
                          onClick={() => startEdit(row)}
                        >
                          <Edit2 />
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          className="text-destructive hover:bg-destructive/10 hover:text-destructive"
                          disabled={deleteMutation.isPending}
                          title={t('adminUsers.deleteTitle', { name: row.fullName })}
                          aria-label={t('adminUsers.deleteTitle', { name: row.fullName })}
                          onClick={() => handleDelete(row)}
                        >
                          <Trash2 />
                        </Button>
                      </div>
                    ),
                  },
                ]}
                />
                <Pagination
                  page={page}
                  totalPages={pageData?.totalPages ?? 0}
                  totalElements={totalUsers}
                  size={USERS_PAGE_SIZE}
                  onPageChange={setPage}
                />
              </>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
