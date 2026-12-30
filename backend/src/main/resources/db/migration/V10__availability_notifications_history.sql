-- Khoảng thời gian chiếm chỗ được lưu cùng booking để kiểm tra lịch trống và chống trùng lặp theo khoảng.
alter table bookings add column if not exists duration_minutes integer;
alter table bookings add column if not exists scheduled_end_at timestamptz;

update bookings b
set duration_minutes = s.duration_minutes,
    scheduled_end_at = b.scheduled_at + make_interval(mins => s.duration_minutes)
from service_catalog s
where b.service_id = s.id
  and (b.duration_minutes is null or b.scheduled_end_at is null);

alter table bookings alter column duration_minutes set not null;
alter table bookings alter column scheduled_end_at set not null;

-- Dữ liệu cũ có thể đã chồng lấn vì trước đây chỉ chặn cùng thời điểm bắt đầu.
-- Dừng migration với thông báo rõ ràng thay vì tạo ràng buộc trên dữ liệu không hợp lệ.
do $$
begin
  if exists (
    select 1 from bookings b
    where b.deleted_at is null and b.status <> 'CANCELLED'
      and exists (
        select 1 from bookings o
        where o.id <> b.id
          and o.pet_id = b.pet_id
          and o.deleted_at is null and o.status <> 'CANCELLED'
          and tstzrange(o.scheduled_at, o.scheduled_end_at, '[)') && tstzrange(b.scheduled_at, b.scheduled_end_at, '[)')
      )
  ) then
    raise exception 'Cannot add overlapping booking constraints: active bookings overlap for the same pet';
  end if;

  if exists (
    select 1 from bookings b
    where b.deleted_at is null and b.status <> 'CANCELLED'
      and exists (
        select 1 from bookings o
        where o.id <> b.id
          and o.service_id = b.service_id
          and o.deleted_at is null and o.status <> 'CANCELLED'
          and tstzrange(o.scheduled_at, o.scheduled_end_at, '[)') && tstzrange(b.scheduled_at, b.scheduled_end_at, '[)')
      )
  ) then
    raise exception 'Cannot add overlapping booking constraints: active bookings overlap for the same service';
  end if;

  if exists (
    select 1 from bookings b
    where b.assigned_staff_id is not null
      and b.deleted_at is null and b.status <> 'CANCELLED'
      and exists (
        select 1 from bookings o
        where o.id <> b.id
          and o.assigned_staff_id = b.assigned_staff_id
          and o.deleted_at is null and o.status <> 'CANCELLED'
          and tstzrange(o.scheduled_at, o.scheduled_end_at, '[)') && tstzrange(b.scheduled_at, b.scheduled_end_at, '[)')
      )
  ) then
    raise exception 'Cannot add overlapping booking constraints: active bookings overlap for the same staff member';
  end if;
end $$;

create extension if not exists btree_gist;

alter table bookings drop constraint if exists ex_bookings_pet_time;
alter table bookings add constraint ex_bookings_pet_time
  exclude using gist (
    pet_id with =,
    tstzrange(scheduled_at, scheduled_end_at, '[)') with &&
  ) where (deleted_at is null and status <> 'CANCELLED');

alter table bookings drop constraint if exists ex_bookings_service_time;
alter table bookings add constraint ex_bookings_service_time
  exclude using gist (
    service_id with =,
    tstzrange(scheduled_at, scheduled_end_at, '[)') with &&
  ) where (deleted_at is null and status <> 'CANCELLED');

alter table bookings drop constraint if exists ex_bookings_staff_time;
alter table bookings add constraint ex_bookings_staff_time
  exclude using gist (
    assigned_staff_id with =,
    tstzrange(scheduled_at, scheduled_end_at, '[)') with &&
  ) where (deleted_at is null and assigned_staff_id is not null and status <> 'CANCELLED');

create index if not exists idx_bookings_active_window
  on bookings (scheduled_at, scheduled_end_at)
  where deleted_at is null and status <> 'CANCELLED';

-- Lịch sử xử lý booking (không bị mất khi booking bị xóa mềm).
create table if not exists booking_events (
  id bigserial primary key,
  booking_id bigint not null references bookings(id),
  type varchar(30) not null,
  from_status varchar(30),
  to_status varchar(30),
  actor_user_id bigint,
  actor_name varchar(160) not null,
  actor_role varchar(30),
  staff_user_id bigint,
  staff_name varchar(160),
  created_at timestamptz not null default now()
);

create index if not exists idx_booking_events_booking_created
  on booking_events (booking_id, created_at, id);

-- Thông báo trong ứng dụng được lưu bền vững cho từng người dùng.
create table if not exists notifications (
  id bigserial primary key,
  user_id bigint not null references users(id),
  booking_id bigint not null references bookings(id),
  type varchar(40) not null,
  actor_name varchar(160),
  pet_name varchar(120),
  read_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists idx_notifications_user_created
  on notifications (user_id, created_at desc, id desc);

create index if not exists idx_notifications_user_unread
  on notifications (user_id, id)
  where read_at is null;
