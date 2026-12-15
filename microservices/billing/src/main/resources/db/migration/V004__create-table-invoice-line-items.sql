create table invoice_line_items (
    invoice_id uuid not null,
    number integer not null,
    name varchar(255) not null,
    amount numeric(38,2) not null,

    constraint fk_invoice_line_items_invoice_id
        foreign key (invoice_id)
            references invoices(id),

    constraint ck_invoice_line_items_number
        check (number > 0),

    constraint ck_invoice_line_items_amount
        check (amount > 0)
);

create index idx_invoice_line_items_invoice_id
    on invoice_line_items (invoice_id);