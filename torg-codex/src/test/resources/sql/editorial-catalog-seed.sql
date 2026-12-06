INSERT INTO torg_publication (id, codex_id, name, primary_product_id)
SELECT id, CASE slot WHEN 1 THEN a ELSE b END, 'Editorial ' || slot, 800000 + slot
FROM editorial_keys WHERE slot IN (1, 2);

-- Free-tier record with both B branches; paid A-only, shared A+B with and without
-- markers, an A-assigned record depending on B, and an unresolved legacy assignment.
INSERT INTO torg_spell (id, name, text)
SELECT id, 'Editorial spell ' || slot,
       CASE WHEN slot IN (3, 6, 7)
            THEN 'Draft. <IF:' || b || '>Owned passage.</IF><IF:!' || b || '>Alternative.</IF>'
            ELSE 'Plain draft.' END
FROM editorial_keys WHERE slot BETWEEN 3 AND 8;
INSERT INTO torg_spell_products (spell_id, product)
SELECT id, CASE slot WHEN 3 THEN 'core-rulebook' WHEN 8 THEN 'editorial-unresolved' ELSE a END
FROM editorial_keys WHERE slot BETWEEN 3 AND 8
UNION ALL SELECT id, b FROM editorial_keys WHERE slot IN (5, 6);

INSERT INTO torg_perk_group (id, name, text)
SELECT id, a || '-group', 'Group description.' FROM editorial_keys WHERE slot = 9;
INSERT INTO torg_perk_group_products (group_id, product)
SELECT id, a FROM editorial_keys WHERE slot = 9;
INSERT INTO torg_perk (id, name, contradiction, perk_group, text)
SELECT id, 'Editorial perk', false, a || '-group', 'Member.' FROM editorial_keys WHERE slot = 10;
INSERT INTO torg_perk_products (perk_id, product)
SELECT id, a FROM editorial_keys WHERE slot = 10;

INSERT INTO torg_spell_list (id, name, text)
SELECT id, 'Editorial spells', 'List.' FROM editorial_keys WHERE slot = 11;
INSERT INTO torg_spell_list_products (list_id, product)
SELECT id, a FROM editorial_keys WHERE slot = 11;
INSERT INTO torg_spell_list_entries (list_id, spell_id, entry_order)
SELECT l.id, s.id, 0 FROM editorial_keys l, editorial_keys s WHERE l.slot = 11 AND s.slot = 4;

INSERT INTO torg_miracle (id, name, text)
SELECT id, 'Editorial miracle', 'Member.' FROM editorial_keys WHERE slot = 12;
INSERT INTO torg_miracle_products (miracle_id, product)
SELECT id, a FROM editorial_keys WHERE slot = 12;
INSERT INTO torg_miracle_list (id, name, text)
SELECT id, 'Editorial miracles', 'List.' FROM editorial_keys WHERE slot = 13;
INSERT INTO torg_miracle_list_products (list_id, product)
SELECT id, a FROM editorial_keys WHERE slot = 13;
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order)
SELECT l.id, m.id, 0 FROM editorial_keys l, editorial_keys m WHERE l.slot = 13 AND m.slot = 12;

INSERT INTO torg_power (id, name, text)
SELECT id, 'Editorial power', 'Member.' FROM editorial_keys WHERE slot = 14;
INSERT INTO torg_power_products (power_id, product)
SELECT id, a FROM editorial_keys WHERE slot = 14;
INSERT INTO torg_power_list (id, name, text)
SELECT id, 'Editorial powers', 'List.' FROM editorial_keys WHERE slot = 15;
INSERT INTO torg_power_list_products (list_id, product)
SELECT id, a FROM editorial_keys WHERE slot = 15;
INSERT INTO torg_power_list_entries (list_id, power_id, entry_order)
SELECT l.id, p.id, 0 FROM editorial_keys l, editorial_keys p WHERE l.slot = 15 AND p.slot = 14;
