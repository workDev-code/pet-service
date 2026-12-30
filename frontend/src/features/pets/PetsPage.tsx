import { zodResolver } from '@hookform/resolvers/zod';
import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query';
import { Edit2, ImagePlus, PawPrint, Trash2, X } from 'lucide-react';
import { useRef, useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { queryClient } from '@/app/queryClient';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card';
import { translateError, useI18n } from '@/i18n';
import { toast } from 'sonner';
import { DataTable } from '../../shared/components/DataTable';
import { Input } from '../../shared/components/Input';
import { PageHeader } from '../../shared/components/PageHeader';
import { Pagination } from '../../shared/components/Pagination';
import { useClampPage, usePagination } from '../../shared/hooks/usePagination';
import { PetResponse } from '../../shared/types/domain';
import { createPet, deletePet, getPetPhotoUrl, listPets, updatePet, uploadPetPhoto } from './petsApi';

const PETS_PAGE_SIZE = 10;

type FormValues = {
  name: string;
  species: string;
  breed?: string;
  weightKg: number;
  notes?: string;
};

const MAX_PHOTO_SIZE_BYTES = 20 * 1024 * 1024;
const SUPPORTED_PHOTO_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp']);

export function PetsPage() {
  const { t } = useI18n();
  const schema = z.object({
    name: z.string().min(1, t('validation.petNameRequired')).max(80, t('validation.petNameTooLong')),
    species: z.string().min(1, t('validation.speciesRequired')).max(60, t('validation.speciesTooLong')),
    breed: z.string().max(80, t('validation.breedTooLong')).optional(),
    weightKg: z.preprocess(
      (value) => (value === '' || value === undefined || value === null ? undefined : Number(value)),
      z.number({ required_error: t('validation.weightRequired'), invalid_type_error: t('validation.weightRequired') })
        .min(0.1, t('validation.weightMin')),
    ),
    notes: z.string().max(1000, t('validation.notesTooLong')).optional(),
  });
  const [editingPet, setEditingPet] = useState<PetResponse | null>(null);
  const [selectedPhoto, setSelectedPhoto] = useState<File | null>(null);
  const [photoPreviewUrl, setPhotoPreviewUrl] = useState<string | null>(null);
  const [photoError, setPhotoError] = useState<string | null>(null);
  const photoInputRef = useRef<HTMLInputElement | null>(null);
  const { page, setPage } = usePagination();
  const { data: pageData, isLoading, error: loadError } = useQuery({
    queryKey: ['pets', { page, size: PETS_PAGE_SIZE }],
    queryFn: () => listPets({ page, size: PETS_PAGE_SIZE }),
    placeholderData: keepPreviousData,
  });
  useClampPage(page, pageData?.totalPages, setPage);
  const pets = pageData?.content ?? [];
  const totalPets = pageData?.totalElements ?? 0;
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      name: '',
      species: '',
      breed: '',
      weightKg: undefined,
      notes: '',
    },
  });
  const createMutation = useMutation({
    mutationFn: createPet,
  });
  const updateMutation = useMutation({
    mutationFn: ({ id, values }: { id: number; values: FormValues }) => updatePet(id, values),
  });
  const deleteMutation = useMutation({
    mutationFn: deletePet,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['pets'] }),
  });
  const photoMutation = useMutation({
    mutationFn: ({ id, file }: { id: number; file: File }) => uploadPetPhoto(id, file),
  });

  const isSaving = createMutation.isPending || updateMutation.isPending || photoMutation.isPending;
  const saveError = createMutation.error || updateMutation.error || photoMutation.error;

  function clearForm() {
    setEditingPet(null);
    setSelectedPhoto(null);
    setPhotoPreviewUrl(null);
    setPhotoError(null);
    form.reset({ name: '', species: '', breed: '', weightKg: undefined, notes: '' });
  }

  function resetPhotoInput() {
    if (photoInputRef.current) {
      photoInputRef.current.value = '';
    }
  }

  function startEdit(pet: PetResponse) {
    setEditingPet(pet);
    setSelectedPhoto(null);
    setPhotoPreviewUrl(null);
    setPhotoError(null);
    form.reset({
      name: pet.name,
      species: pet.species,
      breed: pet.breed ?? '',
      weightKg: pet.weightKg,
      notes: pet.notes ?? '',
    });
  }

  function handleDelete(pet: PetResponse) {
    if (window.confirm(t('pets.deleteConfirm', { name: pet.name }))) {
      deleteMutation.mutate(pet.id);
    }
  }

  function handlePhotoChange(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0] ?? null;
    setSelectedPhoto(null);
    setPhotoError(null);

    if (!file) {
      return;
    }

    if (!SUPPORTED_PHOTO_TYPES.has(file.type)) {
      setPhotoError(t('pets.photoTypeError'));
      event.target.value = '';
      return;
    }

    if (file.size > MAX_PHOTO_SIZE_BYTES) {
      setPhotoError(t('pets.photoSizeError'));
      event.target.value = '';
      return;
    }

    setSelectedPhoto(file);
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setPhotoPreviewUrl(reader.result);
      }
    };
    reader.readAsDataURL(file);
  }

  async function handleSubmit(values: FormValues) {
    if (photoError) {
      // The file never reached the upload step; drop the invalid selection.
      resetPhotoInput();
      return;
    }

    const photo = selectedPhoto;

    if (editingPet) {
      try {
        const pet = await updateMutation.mutateAsync({ id: editingPet.id, values });
        if (photo) {
          await photoMutation.mutateAsync({ id: pet.id, file: photo });
        }
        queryClient.invalidateQueries({ queryKey: ['pets'] });
        clearForm();
        resetPhotoInput();
      } catch {
        // Errors are surfaced via mutation.error.
      }
      return;
    }

    let createdPet: PetResponse;
    try {
      createdPet = await createMutation.mutateAsync(values);
    } catch {
      // Creation failed; keep the form so the user can fix and retry.
      return;
    }

    if (photo) {
      try {
        await photoMutation.mutateAsync({ id: createdPet.id, file: photo });
      } catch (error) {
        // Pet was created; keep it in edit mode so the user can retry the photo.
        toast.error(translateError(error, t, 'pets.photoUploadError'));
        queryClient.invalidateQueries({ queryKey: ['pets'] });
        startEdit({ ...createdPet, photoUrl: null });
        return;
      }
    }

    queryClient.invalidateQueries({ queryKey: ['pets'] });
    clearForm();
    resetPhotoInput();
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('pets.title')} description={t('pets.description')} />

      <div className="grid gap-6 lg:grid-cols-[380px_1fr]">
        <Card className="h-fit gap-0 py-0">
          <CardHeader className="border-b px-5 py-4">
            <CardTitle>{editingPet ? t('pets.editPet') : t('pets.addPet')}</CardTitle>
            <CardDescription>
              {editingPet ? t('pets.editDesc') : t('pets.addDesc')}
            </CardDescription>
          </CardHeader>
          <form onSubmit={form.handleSubmit(handleSubmit)}>
            <CardContent className="grid gap-4 px-5 py-4">
              <Input label={t('pets.petName')} placeholder="Mochi" error={form.formState.errors.name} {...form.register('name')} />
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-1 xl:grid-cols-2">
                <Input label={t('pets.species')} placeholder={t('pets.speciesPlaceholder')} error={form.formState.errors.species} {...form.register('species')} />
                <Input label={t('pets.breed')} placeholder={t('pets.breedPlaceholder')} error={form.formState.errors.breed} {...form.register('breed')} />
              </div>
              <Input
                label={t('pets.weightKg')}
                type="number"
                step="0.01"
                min="0.1"
                placeholder="3.4"
                error={form.formState.errors.weightKg}
                {...form.register('weightKg')}
              />
              <Input label={t('pets.notes')} placeholder={t('pets.notesPlaceholder')} error={form.formState.errors.notes} {...form.register('notes')} />
              <div className="grid gap-2 rounded-lg border bg-muted/30 p-3">
                <div className="flex items-center gap-3">
                  <PetPhoto
                    className="h-14 w-14"
                    src={photoPreviewUrl ?? (editingPet ? getPetPhotoUrl(editingPet.photoUrl) : undefined)}
                    alt={editingPet?.name ?? t('pets.petName')}
                  />
                  <div className="min-w-0 flex-1">
                    <p className="flex items-center gap-1.5 text-sm font-medium"><ImagePlus className="size-4" /> {editingPet ? t('pets.changePhoto') : t('pets.addPhoto')}</p>
                    <p className="text-xs text-muted-foreground">{t('pets.photoFormats')}</p>
                    <input
                      ref={photoInputRef}
                      id="pet-photo-input"
                      className="mt-1 block w-full text-xs text-muted-foreground file:mr-3 file:h-8 file:cursor-pointer file:rounded-md file:border file:border-input file:bg-background file:px-2.5 file:text-xs file:font-medium hover:file:bg-accent"
                      type="file"
                      accept="image/jpeg,image/png,image/webp"
                      onChange={handlePhotoChange}
                    />
                  </div>
                </div>
                {selectedPhoto ? <p className="text-xs text-muted-foreground">{t('pets.selectedPhoto', { name: selectedPhoto.name })}</p> : null}
                {photoError ? <p className="text-xs text-destructive">{photoError}</p> : null}
              </div>
              {saveError ? <p className="text-sm text-destructive">{translateError(saveError, t, 'pets.saveError')}</p> : null}
            </CardContent>
            <CardFooter className="flex flex-wrap gap-2 border-t px-5 py-4">
              <Button type="submit" disabled={isSaving}>
                {isSaving ? t('common.saving') : editingPet ? t('common.saveChanges') : t('pets.addPet')}
              </Button>
              {editingPet ? (
                <Button type="button" variant="outline" onClick={() => { clearForm(); resetPhotoInput(); }}>
                  <X /> {t('common.cancel')}
                </Button>
              ) : null}
            </CardFooter>
          </form>
        </Card>

        <Card className="gap-0 py-0">
          <CardHeader className="border-b px-5 py-4">
            <CardTitle>{t('pets.listTitle')}</CardTitle>
            <CardDescription>{totalPets === 1 ? t('pets.countOne', { count: totalPets }) : t('pets.countMany', { count: totalPets })}</CardDescription>
          </CardHeader>
          <CardContent className="p-0">
            {isLoading ? (
              <p className="px-5 py-6 text-sm text-muted-foreground">{t('common.loading')}</p>
            ) : loadError ? (
              <p className="px-5 py-6 text-sm text-destructive">{t('pets.loadError')}</p>
            ) : (
              <>
                <PetsTable
                  pets={pets}
                  deletingPetId={deleteMutation.isPending ? deleteMutation.variables : undefined}
                  onDelete={handleDelete}
                  onEdit={startEdit}
                />
                <Pagination
                  page={page}
                  totalPages={pageData?.totalPages ?? 0}
                  totalElements={totalPets}
                  size={PETS_PAGE_SIZE}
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

function PetsTable({
  pets,
  deletingPetId,
  onDelete,
  onEdit,
}: {
  pets: PetResponse[];
  deletingPetId?: number;
  onDelete: (pet: PetResponse) => void;
  onEdit: (pet: PetResponse) => void;
}) {
  const { t } = useI18n();
  return (
    <DataTable
      data={pets}
      emptyText={t('pets.empty')}
      columns={[
        {
          key: 'name',
          header: t('pets.tablePet'),
          render: (row) => (
            <div className="flex items-center gap-3">
              <PetPhoto key={getPetPhotoUrl(row.photoUrl) ?? 'none'} className="h-11 w-11" src={getPetPhotoUrl(row.photoUrl)} alt={row.name} />
              <div className="min-w-0">
                <p className="truncate font-medium">{row.name}</p>
                <p className="max-w-56 truncate text-xs text-muted-foreground">{row.notes || t('pets.noNotes')}</p>
              </div>
            </div>
          ),
        },
        { key: 'species', header: t('pets.tableSpecies'), render: (row) => row.species },
        { key: 'breed', header: t('pets.tableBreed'), render: (row) => row.breed || <span className="text-muted-foreground">{t('pets.notProvided')}</span> },
        { key: 'weight', header: t('pets.tableWeight'), render: (row) => row.weightKg + ' kg' },
        {
          key: 'actions',
          header: t('common.actions'),
          render: (row) => (
            <div className="flex gap-1.5">
              <Button
                type="button"
                variant="ghost"
                size="icon"
                title={t('pets.editTitle', { name: row.name })}
                aria-label={t('pets.editTitle', { name: row.name })}
                onClick={() => onEdit(row)}
              >
                <Edit2 />
              </Button>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="text-destructive hover:bg-destructive/10 hover:text-destructive"
                disabled={deletingPetId === row.id}
                title={t('pets.deleteTitle', { name: row.name })}
                aria-label={t('pets.deleteTitle', { name: row.name })}
                onClick={() => onDelete(row)}
              >
                <Trash2 />
              </Button>
            </div>
          ),
        },
      ]}
    />
  );
}

function PetPhoto({ src, alt, className }: { src?: string; alt: string; className: string }) {
  const { t } = useI18n();
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const failed = Boolean(src) && failedSrc === src;

  if (!src || failed) {
    return (
      <div className={'flex shrink-0 items-center justify-center rounded-md border border-dashed bg-muted/40 text-muted-foreground ' + className}>
        <PawPrint className="size-4 opacity-60" aria-hidden="true" />
        <span className="sr-only">{t('common.noPhoto')}</span>
      </div>
    );
  }

  return (
    <img
      className={'shrink-0 rounded-md border object-cover ' + className}
      src={src}
      alt={alt}
      onError={() => setFailedSrc(src ?? null)}
    />
  );
}
