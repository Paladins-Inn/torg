-- Races: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_race (id, name, clearance_level, major, abilities, text, perk_text) VALUES ('5e000000-000b-4000-8000-000000000001', 'SYN-race-Core', NULL, true, '* **SYN ability:** a synthetic racial ability.', 'Synthetic race entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic perk text.');
INSERT INTO torg_race_products (race_id, product) VALUES ('5e000000-000b-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000001', 'CHARISMA', 13);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000001', 'DEXTERITY', 13);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000001', 'MIND', 13);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000001', 'SPIRIT', 13);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000001', 'STRENGTH', 13);

INSERT INTO torg_race (id, name, clearance_level, major, abilities, text, perk_text) VALUES ('5e000000-000b-4000-8000-000000000002', 'SYN-race-Aysle', NULL, true, '* **SYN ability:** a synthetic racial ability.', 'Synthetic race entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic perk text.');
INSERT INTO torg_race_products (race_id, product) VALUES ('5e000000-000b-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_race_products (race_id, product) VALUES ('5e000000-000b-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000002', 'CHARISMA', 14);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000002', 'DEXTERITY', 14);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000002', 'MIND', 14);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000002', 'SPIRIT', 14);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000002', 'STRENGTH', 14);

INSERT INTO torg_race (id, name, clearance_level, major, abilities, text, perk_text) VALUES ('5e000000-000b-4000-8000-000000000003', 'SYN-race-Third', NULL, false, '* **SYN ability:** a synthetic racial ability.', 'Synthetic race entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic perk text.');
INSERT INTO torg_race_products (race_id, product) VALUES ('5e000000-000b-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000003', 'CHARISMA', 15);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000003', 'DEXTERITY', 15);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000003', 'MIND', 15);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000003', 'SPIRIT', 15);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000003', 'STRENGTH', 15);

INSERT INTO torg_race (id, name, clearance_level, major, abilities, text, perk_text) VALUES ('5e000000-000b-4000-8000-000000000004', 'SYN-race-Unassigned', NULL, false, '* **SYN ability:** a synthetic racial ability.', 'Synthetic race entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic perk text.');
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000004', 'CHARISMA', 16);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000004', 'DEXTERITY', 16);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000004', 'MIND', 16);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000004', 'SPIRIT', 16);
INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) VALUES ('5e000000-000b-4000-8000-000000000004', 'STRENGTH', 16);
