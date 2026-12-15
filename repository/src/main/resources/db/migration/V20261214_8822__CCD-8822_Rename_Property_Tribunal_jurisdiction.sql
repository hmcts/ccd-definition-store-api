UPDATE public.jurisdiction
SET name = 'Property Tribunal',
    description = 'Property Tribunal Jurisdiction'
WHERE ${renamePropertyTribunal}
  AND reference = 'PT'
  AND version = (SELECT MAX(version) FROM public.jurisdiction WHERE reference = 'PT')
  AND name = 'Civil Possession'
  AND description = 'Civil Possession Jurisdiction';
