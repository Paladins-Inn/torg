-- Slug-backed relations for the link-stability suite: a free-tier cosm referenced by the A spell list,
-- and the A perk as the list's unlocking perk. Run after editorial-catalog-seed.sql.
INSERT INTO torg_cosm (id, name, slug, text)
SELECT md5('editorial:' || current_setting('editorial.fixture_suite') || ':cosm')::uuid,
       'Links cosm', current_setting('editorial.fixture_suite') || '-cosm', 'Cosm.';
INSERT INTO torg_cosm_products (cosm_id, product)
SELECT md5('editorial:' || current_setting('editorial.fixture_suite') || ':cosm')::uuid, 'core-rulebook';
INSERT INTO torg_spell_list_cosms (list_id, cosm)
SELECT id, current_setting('editorial.fixture_suite') || '-cosm' FROM editorial_keys WHERE slot = 11;
INSERT INTO torg_spell_list_unlocking_perks (list_id, perk_slug)
SELECT id, 'editorial-perk' FROM editorial_keys WHERE slot = 11;
