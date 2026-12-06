-- Collection members for the membership suite (US3). Run after editorial-catalog-seed.sql. Every extra record is
-- named "<suite> …", so editorial-created-cleanup.sql removes it with its element collections. IDs are
-- md5('editorial:<suite>:<key>'), see EditorialTestSupport#fixtureId(String, String).
CREATE TEMP TABLE editorial_extra ON COMMIT DROP AS
SELECT key, md5('editorial:' || current_setting('editorial.fixture_suite') || ':' || key)::uuid AS id,
       current_setting('editorial.fixture_suite') || ' ' || label AS name,
       current_setting('editorial.fixture_suite') || '-' || publication AS product
FROM (VALUES ('spell-a2', 'Spell A2', 'a'), ('spell-b', 'Spell B', 'b'),
             ('miracle-a2', 'Miracle A2', 'a'), ('miracle-b', 'Miracle B', 'b'),
             ('power-a2', 'Power A2', 'a'), ('power-b', 'Power B', 'b'),
             ('group-a2', 'Group A2', 'a'), ('group-b', 'Group B', 'b'),
             ('perk-a2', 'Perk A2', 'a'), ('perk-in-b', 'Perk in B', 'a'), ('perk-b', 'Perk B', 'b'),
             ('checked', 'Checked spells', 'a')) AS extra(key, label, publication);

INSERT INTO torg_spell (id, name, text) SELECT id, name, 'Member.' FROM editorial_extra WHERE key LIKE 'spell-%';
INSERT INTO torg_spell_products (spell_id, product) SELECT id, product FROM editorial_extra WHERE key LIKE 'spell-%';
INSERT INTO torg_miracle (id, name, text) SELECT id, name, 'Member.' FROM editorial_extra WHERE key LIKE 'miracle-%';
INSERT INTO torg_miracle_products (miracle_id, product)
SELECT id, product FROM editorial_extra WHERE key LIKE 'miracle-%';
INSERT INTO torg_power (id, name, text) SELECT id, name, 'Member.' FROM editorial_extra WHERE key LIKE 'power-%';
INSERT INTO torg_power_products (power_id, product) SELECT id, product FROM editorial_extra WHERE key LIKE 'power-%';

INSERT INTO torg_perk_group (id, name, text) SELECT id, name, 'Group.' FROM editorial_extra WHERE key LIKE 'group-%';
INSERT INTO torg_perk_group_products (group_id, product)
SELECT id, product FROM editorial_extra WHERE key LIKE 'group-%';
-- "Perk in B" is an A perk in the B group; "Perk B" is a hidden B member of the A group of slot 9.
INSERT INTO torg_perk (id, name, contradiction, perk_group, text)
SELECT id, name, false, CASE key WHEN 'perk-in-b' THEN current_setting('editorial.fixture_suite') || '-group-b'
                                 WHEN 'perk-b' THEN current_setting('editorial.fixture_suite') || '-a-group' END,
       'Perk.'
FROM editorial_extra WHERE key LIKE 'perk-%';
INSERT INTO torg_perk_products (perk_id, product) SELECT id, product FROM editorial_extra WHERE key LIKE 'perk-%';

-- Hidden B members of the A lists, after their A members, and a hidden B unlocking perk.
INSERT INTO torg_spell_list_entries (list_id, spell_id, entry_order)
SELECT l.id, m.id, 1 FROM editorial_keys l, editorial_extra m WHERE l.slot = 11 AND m.key = 'spell-b';
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order)
SELECT l.id, m.id, 1 FROM editorial_keys l, editorial_extra m WHERE l.slot = 13 AND m.key = 'miracle-b';
INSERT INTO torg_power_list_entries (list_id, power_id, entry_order)
SELECT l.id, m.id, 1 FROM editorial_keys l, editorial_extra m WHERE l.slot = 15 AND m.key = 'power-b';
INSERT INTO torg_spell_list_unlocking_perks (list_id, perk_slug)
SELECT id, current_setting('editorial.fixture_suite') || '-perk-b' FROM editorial_keys WHERE slot = 11;

-- A separate A list for rejected selections: one visible and one hidden member.
INSERT INTO torg_spell_list (id, name, text) SELECT id, name, 'Checked.' FROM editorial_extra WHERE key = 'checked';
INSERT INTO torg_spell_list_products (list_id, product) SELECT id, product FROM editorial_extra WHERE key = 'checked';
INSERT INTO torg_spell_list_entries (list_id, spell_id, entry_order)
SELECT l.id, s.id, 0 FROM editorial_extra l, editorial_keys s WHERE l.key = 'checked' AND s.slot = 4;
INSERT INTO torg_spell_list_entries (list_id, spell_id, entry_order)
SELECT l.id, s.id, 1 FROM editorial_extra l, editorial_extra s WHERE l.key = 'checked' AND s.key = 'spell-b';

-- Member-side selection (FR-019, T058). "m-<type>" is in its A list and its B list; "m-<type>-list-a2" already has
-- a member, so additions are appended. "r-spell" is only in the B list, "s-spell" and "c-spell" in no list. The
-- 105 A "Bulk list" spell lists sort before every "Member spell list", so the A lists to add lie beyond the first
-- 100 eligible targets. "m-perk" is in an A group, "m-perk-in-b" in a B group.
CREATE TEMP TABLE editorial_member ON COMMIT DROP AS
SELECT key, md5('editorial:' || current_setting('editorial.fixture_suite') || ':' || key)::uuid AS id,
       current_setting('editorial.fixture_suite') || ' ' || label AS name,
       current_setting('editorial.fixture_suite') || '-' || publication AS product
FROM (VALUES ('m-spell', 'Member spell', 'a'), ('m-spell-list-a', 'Member spell list a', 'a'),
             ('m-spell-list-a2', 'Member spell list a2', 'a'), ('m-spell-list-a3', 'Member spell list a3', 'a'),
             ('m-spell-list-b', 'Member spell list b', 'b'), ('m-spell-list-zeta', 'Member spell list zeta', 'a'),
             ('s-spell', 'Search spell', 'a'), ('r-spell', 'Read-only spell', 'a'), ('c-spell', 'Conflict spell', 'a'),
             ('m-miracle', 'Member miracle', 'a'), ('m-miracle-list-a', 'Member miracle list a', 'a'),
             ('m-miracle-list-a2', 'Member miracle list a2', 'a'), ('m-miracle-list-a3', 'Member miracle list a3', 'a'),
             ('m-miracle-list-b', 'Member miracle list b', 'b'),
             ('m-power', 'Member power', 'a'), ('m-power-list-a', 'Member power list a', 'a'),
             ('m-power-list-a2', 'Member power list a2', 'a'), ('m-power-list-a3', 'Member power list a3', 'a'),
             ('m-power-list-b', 'Member power list b', 'b'),
             ('m-group-a', 'Member group a', 'a'), ('m-group-a2', 'Member group a2', 'a'),
             ('m-group-b', 'Member group b', 'b'), ('m-perk', 'Member perk', 'a'),
             ('m-perk-in-b', 'Member perk in b', 'a')) AS member(key, label, publication);

INSERT INTO torg_spell (id, name, text) SELECT id, name, 'Member.' FROM editorial_member
WHERE key IN ('m-spell', 's-spell', 'r-spell', 'c-spell');
INSERT INTO torg_spell_products (spell_id, product) SELECT id, product FROM editorial_member
WHERE key IN ('m-spell', 's-spell', 'r-spell', 'c-spell');
INSERT INTO torg_spell_list (id, name, text) SELECT id, name, 'List.' FROM editorial_member
WHERE key LIKE 'm-spell-list-%';
INSERT INTO torg_spell_list_products (list_id, product) SELECT id, product FROM editorial_member
WHERE key LIKE 'm-spell-list-%';
INSERT INTO torg_spell_list (id, name, text)
SELECT md5('editorial:' || current_setting('editorial.fixture_suite') || ':bulk-' || n)::uuid,
       current_setting('editorial.fixture_suite') || ' Bulk list ' || lpad(n::text, 3, '0'), 'Bulk.'
FROM generate_series(1, 105) AS bulk(n);
INSERT INTO torg_spell_list_products (list_id, product)
SELECT md5('editorial:' || current_setting('editorial.fixture_suite') || ':bulk-' || n)::uuid,
       current_setting('editorial.fixture_suite') || '-a'
FROM generate_series(1, 105) AS bulk(n);
INSERT INTO torg_spell_list_entries (list_id, spell_id, entry_order)
SELECT l.id, m.id, 0 FROM editorial_member l, editorial_member m
WHERE l.key IN ('m-spell-list-a', 'm-spell-list-b') AND m.key = 'm-spell';
INSERT INTO torg_spell_list_entries (list_id, spell_id, entry_order)
SELECT l.id, m.id, 1 FROM editorial_member l, editorial_member m WHERE l.key = 'm-spell-list-b' AND m.key = 'r-spell';
INSERT INTO torg_spell_list_entries (list_id, spell_id, entry_order)
SELECT l.id, s.id, 0 FROM editorial_member l, editorial_keys s WHERE l.key = 'm-spell-list-a2' AND s.slot = 4;

INSERT INTO torg_miracle (id, name, text) SELECT id, name, 'Member.' FROM editorial_member WHERE key = 'm-miracle';
INSERT INTO torg_miracle_products (miracle_id, product) SELECT id, product FROM editorial_member WHERE key = 'm-miracle';
INSERT INTO torg_miracle_list (id, name, text) SELECT id, name, 'List.' FROM editorial_member
WHERE key LIKE 'm-miracle-list-%';
INSERT INTO torg_miracle_list_products (list_id, product) SELECT id, product FROM editorial_member
WHERE key LIKE 'm-miracle-list-%';
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order)
SELECT l.id, m.id, 0 FROM editorial_member l, editorial_member m
WHERE l.key IN ('m-miracle-list-a', 'm-miracle-list-b') AND m.key = 'm-miracle';
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order)
SELECT l.id, s.id, 0 FROM editorial_member l, editorial_keys s WHERE l.key = 'm-miracle-list-a2' AND s.slot = 12;

INSERT INTO torg_power (id, name, text) SELECT id, name, 'Member.' FROM editorial_member WHERE key = 'm-power';
INSERT INTO torg_power_products (power_id, product) SELECT id, product FROM editorial_member WHERE key = 'm-power';
INSERT INTO torg_power_list (id, name, text) SELECT id, name, 'List.' FROM editorial_member
WHERE key LIKE 'm-power-list-%';
INSERT INTO torg_power_list_products (list_id, product) SELECT id, product FROM editorial_member
WHERE key LIKE 'm-power-list-%';
INSERT INTO torg_power_list_entries (list_id, power_id, entry_order)
SELECT l.id, m.id, 0 FROM editorial_member l, editorial_member m
WHERE l.key IN ('m-power-list-a', 'm-power-list-b') AND m.key = 'm-power';
INSERT INTO torg_power_list_entries (list_id, power_id, entry_order)
SELECT l.id, s.id, 0 FROM editorial_member l, editorial_keys s WHERE l.key = 'm-power-list-a2' AND s.slot = 14;

INSERT INTO torg_perk_group (id, name, text) SELECT id, name, 'Group.' FROM editorial_member WHERE key LIKE 'm-group-%';
INSERT INTO torg_perk_group_products (group_id, product) SELECT id, product FROM editorial_member
WHERE key LIKE 'm-group-%';
INSERT INTO torg_perk (id, name, contradiction, perk_group, text)
SELECT p.id, p.name, false, lower(replace(g.name, ' ', '-')), 'Perk.' FROM editorial_member p, editorial_member g
WHERE p.key = 'm-perk' AND g.key = 'm-group-a' OR p.key = 'm-perk-in-b' AND g.key = 'm-group-b';
INSERT INTO torg_perk_products (perk_id, product) SELECT id, product FROM editorial_member WHERE key LIKE 'm-perk%';
