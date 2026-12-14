CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_dgcf_display_group_id_case_field_id
    ON public.display_group_case_field USING btree (display_group_id, case_field_id);
