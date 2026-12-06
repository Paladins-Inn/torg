-- Run before editorial-catalog-cleanup.sql when the corresponding resource seed is used.
DELETE FROM torg_editorial_publication_resource WHERE publication_id IN (SELECT id FROM editorial_keys);
