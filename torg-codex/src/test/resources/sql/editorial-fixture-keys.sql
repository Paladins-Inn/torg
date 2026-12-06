-- Recomputed in the seed and cleanup transactions. Missing suite configuration is an error.
CREATE TEMP TABLE editorial_keys ON COMMIT DROP AS
SELECT slot, md5('editorial:' || current_setting('editorial.fixture_suite') || ':' || slot)::uuid AS id,
       current_setting('editorial.fixture_suite') || '-a' AS a,
       current_setting('editorial.fixture_suite') || '-b' AS b
FROM generate_series(1, 15) AS slots(slot);
