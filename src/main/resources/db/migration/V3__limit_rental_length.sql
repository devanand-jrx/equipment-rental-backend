ALTER TABLE rental ADD CONSTRAINT ck_rental_at_most_90_days CHECK (end_date < start_date + INTERVAL '90' DAY);
