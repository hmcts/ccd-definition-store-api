UPDATE public.jurisdiction AS jurisdiction
SET name = 'Property Tribunal',
    description = 'Property Tribunal Jurisdiction'
WHERE ${renamePropertyTribunal}
  AND jurisdiction.reference = 'PT'
  AND jurisdiction.name = 'Civil Possession'
  AND (jurisdiction.description IS NULL OR jurisdiction.description = 'Civil Possession Jurisdiction')
  AND (
      jurisdiction.version = (SELECT MAX(version) FROM public.jurisdiction WHERE reference = 'PT')
      OR EXISTS (
          SELECT 1 FROM public.jurisdiction_ui_config AS ui_config
          WHERE ui_config.jurisdiction_id = jurisdiction.id
      )
  );
