ALTER TABLE public.blood_requests
    DROP CONSTRAINT IF EXISTS blood_requests_status_check;

ALTER TABLE public.blood_requests
    ADD CONSTRAINT blood_requests_status_check
        CHECK (status IN ('pending', 'matching', 'matched', 'fulfilled', 'cancelled', 'expired'));

ALTER TABLE public.admin_audit_logs
    ADD COLUMN IF NOT EXISTS metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
    ADD COLUMN IF NOT EXISTS idempotency_key varchar(100);

CREATE UNIQUE INDEX IF NOT EXISTS admin_audit_logs_idempotency_key_uq
    ON public.admin_audit_logs (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS blood_requests_admin_priority_idx
    ON public.blood_requests (urgency, required_date, created_at DESC);

CREATE INDEX IF NOT EXISTS donors_admin_status_idx
    ON public.donors (is_active, availability, created_at DESC);

CREATE INDEX IF NOT EXISTS admin_audit_logs_created_at_idx
    ON public.admin_audit_logs (created_at DESC, id DESC);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint constraint_row
        WHERE constraint_row.conrelid = 'public.admin_audit_logs'::regclass
          AND constraint_row.contype = 'f'
          AND constraint_row.confrelid = 'public.profiles'::regclass
    ) THEN
        ALTER TABLE public.admin_audit_logs
            ADD CONSTRAINT admin_audit_logs_admin_id_fkey
            FOREIGN KEY (admin_id) REFERENCES public.profiles(id) ON DELETE RESTRICT;
    END IF;
END
$$;
