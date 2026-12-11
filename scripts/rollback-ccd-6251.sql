-- Manual PostgreSQL rollback; run with psql after stopping application and migration jobs.
-- See rollback-ccd-6251.md. This script intentionally lives outside Flyway locations.
\set ON_ERROR_STOP on

BEGIN;
SET LOCAL lock_timeout = '10s';

LOCK TABLE public.flyway_schema_history IN EXCLUSIVE MODE;
LOCK TABLE public.display_group_case_field IN ACCESS EXCLUSIVE MODE;

DO $$
BEGIN
    IF (SELECT count(*) FROM public.flyway_schema_history
        WHERE version = '20260709.6251'
           OR script = 'V20260709_6251__CCD-6251_CaseTypeTab_ListElementCode.sql') <> 1
       OR NOT EXISTS (
           SELECT 1 FROM public.flyway_schema_history
           WHERE version = '20260709.6251'
             AND script = 'V20260709_6251__CCD-6251_CaseTypeTab_ListElementCode.sql'
             AND type = 'SQL'
             AND success
       ) THEN
        RAISE EXCEPTION 'Expected exactly one successful CCD-6251 migration history entry';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.display_group_case_field
        GROUP BY display_group_id, case_field_id
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot restore whole-field uniqueness: duplicate tab/case-field rows exist'
            USING HINT = 'Review and resolve duplicate rows before retrying; no rows are deleted by this script.';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.display_group_case_field
        WHERE case_field_element_path IS NOT NULL
    ) THEN
        RAISE EXCEPTION 'Cannot drop case_field_element_path: populated subfield paths exist'
            USING HINT = 'Preserve or resolve subfield data explicitly before retrying.';
    END IF;
END;
$$;

ALTER TABLE ONLY public.display_group_case_field
    ADD CONSTRAINT unique_display_group_case_field_display_group_id_case_field_id
    UNIQUE (display_group_id, case_field_id);

DROP INDEX public.unique_dgcf_whole_case_field;
DROP INDEX public.unique_dgcf_case_field_element_path;

ALTER TABLE public.display_group_case_field
    DROP COLUMN case_field_element_path;

DELETE FROM public.flyway_schema_history
WHERE version = '20260709.6251'
  AND script = 'V20260709_6251__CCD-6251_CaseTypeTab_ListElementCode.sql'
  AND type = 'SQL'
  AND success;

COMMIT;
