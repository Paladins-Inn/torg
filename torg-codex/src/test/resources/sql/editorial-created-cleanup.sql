-- Removes the records a suite created through the editor (audited creations by the suite's editors, whose
-- subjects start with "<suite>-", names starting with "<suite> " and publication Codex IDs starting with
-- "<suite>-") together with every element-collection row of them and of the suite's fixture keys.
-- Run after editorial-fixture-keys.sql and before the resource and catalog cleanup.
CREATE TEMP TABLE editorial_created ON COMMIT DROP AS
SELECT id FROM editorial_keys
UNION SELECT a.target_id FROM torg_editorial_audit a JOIN torg_editorial_identity i ON i.id = a.actor_id
WHERE a.action = 'create' AND i.subject LIKE current_setting('editorial.fixture_suite') || '-%'
UNION SELECT id FROM torg_article WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_cosm WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT md5('editorial:' || current_setting('editorial.fixture_suite') || ':cosm')::uuid
UNION SELECT id FROM torg_item WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_miracle WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_miracle_list WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_perk WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_perk_group WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_power WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_power_list WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_publication WHERE codex_id LIKE current_setting('editorial.fixture_suite') || '-%'
UNION SELECT id FROM torg_race WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_shard WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_spell WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_spell_list WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_tag WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_threat WHERE name LIKE current_setting('editorial.fixture_suite') || ' %'
UNION SELECT id FROM torg_vehicle WHERE name LIKE current_setting('editorial.fixture_suite') || ' %';

DELETE FROM torg_editorial_publication_resource WHERE publication_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_publication_product_ids WHERE publication_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_cosm_products WHERE cosm_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_cosm_axioms WHERE cosm_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_item_products WHERE item_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_item_cosms WHERE item_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle_products WHERE miracle_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle_required_skills WHERE miracle_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle_list_products WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle_list_cosms WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle_list_unlocking_perks WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle_list_entries WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_perk_group_products WHERE group_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_perk_products WHERE perk_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_perk_cosms WHERE perk_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power_products WHERE power_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power_required_skills WHERE power_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power_list_products WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power_list_cosms WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power_list_unlocking_perks WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power_list_entries WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_race_products WHERE race_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_race_attribute_limits WHERE race_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_shard_products WHERE shard_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_shard_cosms WHERE shard_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell_products WHERE spell_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell_required_skills WHERE spell_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell_list_products WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell_list_cosms WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell_list_unlocking_perks WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell_list_entries WHERE list_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_threat_products WHERE threat_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_threat_cosms WHERE threat_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_threat_skills WHERE threat_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_threat_equipment WHERE threat_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_threat_perks WHERE threat_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_threat_special_abilities WHERE threat_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_vehicle_products WHERE vehicle_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_vehicle_cosms WHERE vehicle_id IN (SELECT id FROM editorial_created);
DELETE FROM torg_vehicle_weaponry WHERE vehicle_id IN (SELECT id FROM editorial_created);

DELETE FROM torg_article WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_cosm WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_item WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle_list WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_miracle WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_perk WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_perk_group WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power_list WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_power WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_race WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_shard WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell_list WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_spell WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_tag WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_threat WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_vehicle WHERE id IN (SELECT id FROM editorial_created);
DELETE FROM torg_publication WHERE id IN (SELECT id FROM editorial_created);
