-- Indexes supporting the paginated list endpoints (ORDER BY created_at desc, id desc).
-- Partial indexes match the soft-delete filter used by the JPA entities (@Where deleted_at is null).

create index if not exists idx_bookings_created_at
  on bookings (created_at desc, id desc)
  where deleted_at is null;

create index if not exists idx_bookings_customer_created_at
  on bookings (customer_id, created_at desc, id desc)
  where deleted_at is null;

create index if not exists idx_bookings_staff_created_at
  on bookings (assigned_staff_id, created_at desc, id desc)
  where deleted_at is null and assigned_staff_id is not null;

-- Matches the "sort by status" option: PENDING, ASSIGNED, COMPLETED, CANCELLED, then newest first.
create index if not exists idx_bookings_status_rank_created_at
  on bookings (
    (case status
       when 'PENDING' then 0
       when 'ASSIGNED' then 1
       when 'COMPLETED' then 2
       else 3
     end),
    created_at desc,
    id desc
  )
  where deleted_at is null;

create index if not exists idx_pets_owner_created_at
  on pets (owner_id, created_at desc, id desc)
  where deleted_at is null;

create index if not exists idx_users_role_created_at
  on users (role, created_at desc, id desc)
  where deleted_at is null;

create index if not exists idx_users_deleted_at
  on users (deleted_at desc, id desc)
  where deleted_at is not null;
