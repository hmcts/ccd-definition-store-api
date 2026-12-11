# CCD-6251 database rollback

The reverted application removes CaseTypeTab `ListElementCode` support and the
`V20260709_6251` migration file. Existing databases need a separate manual rollback
before starting that application. Removing the file alone does not undo applied DDL.

`rollback-ccd-6251.sql` restores the original unique constraint on
`(display_group_id, case_field_id)`, drops the two CCD-6251 partial unique indexes
and `case_field_element_path` column, and deletes only the matching successful
`20260709.6251` entry from `public.flyway_schema_history`. All changes occur in one
transaction. The later `V20260709_6250` lookup index and its history entry are retained.

## Run against an existing database

1. Back up the database and confirm the target connection. Stop all Definition Store
   application instances and migration jobs using that database until rollback and
   deployment are complete. The old application artifact still contains the removed
   migration and could apply it again after its history entry is deleted.
2. Inspect the affected schema and data:

   ```sql
   SELECT installed_rank, version, script, success
   FROM public.flyway_schema_history
   WHERE version = '20260709.6251';

   SELECT display_group_id, case_field_id, count(*)
   FROM public.display_group_case_field
   GROUP BY display_group_id, case_field_id
   HAVING count(*) > 1;

   SELECT id, display_group_id, case_field_id, case_field_element_path
   FROM public.display_group_case_field
   WHERE case_field_element_path IS NOT NULL;
   ```

   The script refuses to run if the migration history does not match, duplicate
   tab/case-field rows exist, or any subfield paths are populated. Resolve data
   explicitly before retrying; the script does not delete definition rows or clear
   subfield values. If this migration was never applied, do not run the script.
3. From the repository root, execute against the intended PostgreSQL service:

   ```bash
   psql "service=<target-service>" -X --file=scripts/rollback-ccd-6251.sql
   ```

   The script expects the application tables and Flyway history in `public`.
   Any error aborts the transaction. The successful history deletion reports
   `DELETE 1`, followed by `COMMIT`.
4. Confirm that the migration query above returns no rows and inspect
   `\d public.display_group_case_field`: the original unique constraint should
   exist, while the subfield column and two partial indexes should be absent.
   Deploy the reverted application and run its normal Flyway validation/migration
   startup checks before allowing definition imports.

Fresh databases need no manual rollback: the removed migration is no longer applied.
Do not put the rollback script in Flyway's migration directory. It must execute
before startup validates the removed migration's history, and it deliberately
removes that specific history record rather than creating another versioned migration.
