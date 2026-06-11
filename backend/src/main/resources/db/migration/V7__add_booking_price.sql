alter table bookings add column if not exists price numeric(10,2);

update bookings b
set price = s.price
from service_catalog s
where b.service_id = s.id
  and b.price is null;

alter table bookings alter column price set not null;
