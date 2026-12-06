-- Append to the class seed batch when T010's resource mapping schema is installed.
INSERT INTO torg_editorial_publication_resource (publication_id, resource_id)
SELECT id, md5('uma:' || id::text)::uuid FROM editorial_keys WHERE slot IN (1, 2);
