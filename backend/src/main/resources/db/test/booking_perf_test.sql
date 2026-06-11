-- Performance test script for learning PostgreSQL index behavior.
-- This file is intentionally outside Flyway migrations.

-- ======================================
-- 0) Setup table
-- ======================================
drop table if exists booking_perf_test;

create table booking_perf_test (
  id bigserial primary key,
  pet_id bigint not null,
  service_id bigint not null,
  staff_id bigint,
  scheduled_at timestamp not null,
  status varchar(20) not null,
  price numeric(10, 2),
  note text,
  created_at timestamp not null default now(),
  updated_at timestamp,
  deleted_at timestamp
);

-- ======================================
-- 1) Insert sample data (500,000 rows)
-- ======================================
insert into booking_perf_test (
  pet_id,
  service_id,
  staff_id,
  scheduled_at,
  status,
  price,
  note,
  updated_at,
  deleted_at
)
select
  (random() * 10000)::int + 1,
  (random() * 100)::int + 1,
  case when random() < 0.8 then (random() * 500)::int + 1 else null end,
  timestamp '2026-01-01'
    + ((random() * 180)::int || ' days')::interval
    + ((random() * 24)::int || ' hours')::interval,
  case
    when random() < 0.7 then 'CONFIRMED'
    when random() < 0.9 then 'PENDING'
    else 'CANCELLED'
  end,
  ((random() * 900000) + 100000)::numeric(10, 2),
  md5(random()::text),
  now(),
  null
from generate_series(1, 500000);

analyze booking_perf_test;

-- ======================================
-- 2) Before index: check query plan
-- ======================================
explain analyze
select *
from booking_perf_test
where pet_id = 1234
  and deleted_at is null
  and status <> 'CANCELLED';

-- ======================================
-- 3) Add index similar to bookings logic
-- ======================================
create unique index ux_booking_perf_test_pet_scheduled_active
  on booking_perf_test (pet_id, scheduled_at)
  where deleted_at is null and status <> 'CANCELLED';

analyze booking_perf_test;

-- ======================================
-- 4) After index: run same plan again
-- ======================================
explain analyze
select *
from booking_perf_test
where pet_id = 1234
  and deleted_at is null
  and status <> 'CANCELLED';

-- Optional slot-conflict query (closer to real booking checks)
explain analyze
select *
from booking_perf_test
where pet_id = 1234
  and scheduled_at = timestamp '2026-03-01 09:00:00'
  and deleted_at is null
  and status <> 'CANCELLED';

-- ======================================
-- 5) Cleanup (uncomment if needed)
-- ======================================
-- drop table if exists booking_perf_test;
