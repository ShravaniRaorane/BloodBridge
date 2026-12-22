ALTER TABLE public.donors
    ADD COLUMN latitude DOUBLE PRECISION,
    ADD COLUMN longitude DOUBLE PRECISION,
    ADD CONSTRAINT donors_latitude_range_check
        CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    ADD CONSTRAINT donors_longitude_range_check
        CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180);

ALTER TABLE public.blood_requests
    ADD COLUMN latitude DOUBLE PRECISION,
    ADD COLUMN longitude DOUBLE PRECISION,
    ADD COLUMN radius_km INTEGER NOT NULL DEFAULT 10,
    ADD CONSTRAINT blood_requests_latitude_range_check
        CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    ADD CONSTRAINT blood_requests_longitude_range_check
        CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    ADD CONSTRAINT blood_requests_radius_km_range_check
        CHECK (radius_km BETWEEN 1 AND 100);
