-- Tags of EditorialTagsIT (ADR-035): a root tag and its child, named with the suite prefix so that
-- editorial-created-cleanup.sql removes them. Run after editorial-fixture-keys.sql.
INSERT INTO torg_tag (id, name, parent_id)
VALUES (md5('editorial:' || current_setting('editorial.fixture_suite') || ':magic')::uuid,
        current_setting('editorial.fixture_suite') || ' Magic', NULL);
INSERT INTO torg_tag (id, name, parent_id)
VALUES (md5('editorial:' || current_setting('editorial.fixture_suite') || ':fire')::uuid,
        current_setting('editorial.fixture_suite') || ' Fire',
        md5('editorial:' || current_setting('editorial.fixture_suite') || ':magic')::uuid);
