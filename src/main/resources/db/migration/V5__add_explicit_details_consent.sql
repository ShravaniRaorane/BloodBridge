ALTER TABLE public.donors
    ADD COLUMN profile_details_consent BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.blood_requests
    ADD COLUMN share_additional_details BOOLEAN NOT NULL DEFAULT FALSE;
