-- Trigger phát NOTIFY mỗi khi bảng bookings thay đổi (INSERT / UPDATE / DELETE).
-- Backend (Java) sẽ LISTEN kênh 'bookings_changed' và đẩy sự kiện xuống client qua SSE.

create or replace function notify_bookings_changed()
returns trigger
language plpgsql
as $$
declare
  payload jsonb;
begin
  payload := jsonb_build_object(
    'table', 'bookings',
    'op',    tg_op,
    'id',    coalesce(new.id, old.id)
  );

  perform pg_notify('bookings_changed', payload::text);

  return null;
end;
$$;

drop trigger if exists trg_bookings_notify on bookings;

create trigger trg_bookings_notify
after insert or update or delete on bookings
for each row
execute function notify_bookings_changed();
