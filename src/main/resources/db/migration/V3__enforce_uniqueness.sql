CREATE UNIQUE INDEX IF NOT EXISTS donors_user_id_uq
    ON public.donors (user_id);

CREATE UNIQUE INDEX IF NOT EXISTS donor_connections_request_donor_uq
    ON public.donor_connections (request_id, donor_id);
