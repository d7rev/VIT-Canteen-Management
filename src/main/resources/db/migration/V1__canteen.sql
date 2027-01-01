create table stalls (
  id varchar(32) primary key,
  counter bigint not null default 0,
  paused boolean not null default false,
  auto_accept boolean not null default false,
  availability jsonb not null default '{}'
);
insert into stalls(id) values ('mayuri'), ('bistro'), ('dakshin');

create table orders (
  id uuid primary key,
  customer uuid not null,
  canteen varchar(32) not null references stalls(id),
  token varchar(32) not null,
  who varchar(80) not null,
  lines jsonb not null,
  total bigint not null check (total > 0),
  state varchar(20) not null check (state in ('PLACED','ACCEPTED','READY','DELIVERED','REJECTED')),
  placed_at bigint not null,
  scheduled_for bigint,
  accepted_at bigint,
  ready_at bigint,
  delivered_at bigint,
  eta integer,
  reason varchar(100),
  rating integer check (rating between 1 and 5),
  feedback varchar(500),
  unique(canteen, token)
);
create index orders_time on orders(placed_at);
create index orders_queue on orders(canteen,state);
