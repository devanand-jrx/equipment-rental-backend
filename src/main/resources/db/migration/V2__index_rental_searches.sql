CREATE INDEX idx_rental_start_id ON rental (start_date, id);

CREATE INDEX idx_rental_phone_start_id ON rental (customer_phone, start_date, id);
