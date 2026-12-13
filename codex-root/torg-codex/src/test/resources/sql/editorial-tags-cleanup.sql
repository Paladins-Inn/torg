-- Removes the tag assignments of the suite's fixture entries (ADR-035). Run after editorial-fixture-keys.sql and
-- before editorial-created-cleanup.sql, which removes the suite's tags.
DELETE FROM torg_entry_tag WHERE entry_id IN (SELECT id FROM editorial_keys);
