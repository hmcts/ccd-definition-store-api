UPDATE public.jurisdiction AS jurisdiction
SET name = CASE
        WHEN jurisdiction.name = 'Civil Possession' THEN 'Property Tribunal'
        ELSE jurisdiction.name
    END,
    description = CASE
        WHEN jurisdiction.description IS NULL OR jurisdiction.description = 'Civil Possession Jurisdiction'
            THEN 'Property Tribunal Jurisdiction'
        ELSE jurisdiction.description
    END
WHERE ${renamePropertyTribunal}
  AND jurisdiction.reference = 'PT'
  AND (
      jurisdiction.name = 'Civil Possession'
      OR jurisdiction.description IS NULL
      OR jurisdiction.description = 'Civil Possession Jurisdiction'
  )
  AND (
      jurisdiction.version = (SELECT MAX(version) FROM public.jurisdiction WHERE reference = 'PT')
      OR EXISTS (
          SELECT 1 FROM public.jurisdiction_ui_config AS ui_config
          WHERE ui_config.jurisdiction_id = jurisdiction.id
      )
  );
