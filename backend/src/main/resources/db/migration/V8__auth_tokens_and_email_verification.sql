alter table users add column if not exists email_verified boolean not null default true;

create table if not exists refresh_tokens (
  id bigserial primary key,
  user_id bigint not null references users(id),
  token_hash varchar(64) not null unique,
  expires_at timestamptz not null,
  revoked_at timestamptz,
  last_used_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists idx_refresh_tokens_user_id on refresh_tokens(user_id);
create index if not exists idx_refresh_tokens_expires_at on refresh_tokens(expires_at);

create table if not exists email_verification_tokens (
  id bigserial primary key,
  user_id bigint not null references users(id),
  token_hash varchar(64) not null unique,
  expires_at timestamptz not null,
  used_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists idx_email_verification_tokens_user_id on email_verification_tokens(user_id);

create table if not exists password_reset_tokens (
  id bigserial primary key,
  user_id bigint not null references users(id),
  token_hash varchar(64) not null unique,
  expires_at timestamptz not null,
  used_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists idx_password_reset_tokens_user_id on password_reset_tokens(user_id);
