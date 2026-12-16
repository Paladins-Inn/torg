-- Threats: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_threat (id, name, clearance_level, "unique", sub_name, quote, text, attr_charisma, attr_dexterity, attr_mind, attr_spirit, attr_strength, move_walk, move_fly, move_swim, tough, shock, wounds, possibilities) VALUES ('5e000000-000f-4000-8000-000000000001', 'SYN-threat-Core', NULL, true, 'Synthetic foe', 'A synthetic quote.', 'Synthetic threat entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', '8', '9', '8', '7', '9', '9', '', '', '10', '9', '1', 'Never');
INSERT INTO torg_threat_products (threat_id, product) VALUES ('5e000000-000f-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_threat_cosms (threat_id, cosm) VALUES ('5e000000-000f-4000-8000-000000000001', 'syn-cosm-core');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000001', 'DODGE', '10');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000001', 'FIND', '9');
INSERT INTO torg_threat_equipment (threat_id, item_id) VALUES ('5e000000-000f-4000-8000-000000000001', 'SYN-item-Core');
INSERT INTO torg_threat_perks (threat_id, perk_id) VALUES ('5e000000-000f-4000-8000-000000000001', '<perk:syn-perk-core>');
INSERT INTO torg_threat_special_abilities (threat_id, ability_name, ability_description) VALUES ('5e000000-000f-4000-8000-000000000001', 'SYN ability', 'A synthetic special ability.');

INSERT INTO torg_threat (id, name, clearance_level, "unique", sub_name, quote, text, attr_charisma, attr_dexterity, attr_mind, attr_spirit, attr_strength, move_walk, move_fly, move_swim, tough, shock, wounds, possibilities) VALUES ('5e000000-000f-4000-8000-000000000002', 'SYN-threat-Aysle', NULL, false, 'Synthetic foe', 'A synthetic quote.', 'Synthetic threat entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', '9', '10', '9', '8', '10', '10', '', '', '11', '10', '2', 'Never');
INSERT INTO torg_threat_products (threat_id, product) VALUES ('5e000000-000f-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_threat_products (threat_id, product) VALUES ('5e000000-000f-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_threat_cosms (threat_id, cosm) VALUES ('5e000000-000f-4000-8000-000000000002', 'syn-cosm-core');
INSERT INTO torg_threat_cosms (threat_id, cosm) VALUES ('5e000000-000f-4000-8000-000000000002', 'syn-cosm-aysle');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000002', 'DODGE', '11');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000002', 'FIND', '10');
INSERT INTO torg_threat_equipment (threat_id, item_id) VALUES ('5e000000-000f-4000-8000-000000000002', 'SYN-item-Core');
INSERT INTO torg_threat_perks (threat_id, perk_id) VALUES ('5e000000-000f-4000-8000-000000000002', '<perk:syn-perk-core>');
INSERT INTO torg_threat_special_abilities (threat_id, ability_name, ability_description) VALUES ('5e000000-000f-4000-8000-000000000002', 'SYN ability', 'A synthetic special ability.');

INSERT INTO torg_threat (id, name, clearance_level, "unique", sub_name, quote, text, attr_charisma, attr_dexterity, attr_mind, attr_spirit, attr_strength, move_walk, move_fly, move_swim, tough, shock, wounds, possibilities) VALUES ('5e000000-000f-4000-8000-000000000003', 'SYN-threat-Third', NULL, false, 'Synthetic foe', 'A synthetic quote.', 'Synthetic threat entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', '10', '11', '10', '9', '11', '11', '', '', '12', '11', '3', 'Never');
INSERT INTO torg_threat_products (threat_id, product) VALUES ('5e000000-000f-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_threat_cosms (threat_id, cosm) VALUES ('5e000000-000f-4000-8000-000000000003', 'syn-cosm-third');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000003', 'DODGE', '12');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000003', 'FIND', '11');
INSERT INTO torg_threat_equipment (threat_id, item_id) VALUES ('5e000000-000f-4000-8000-000000000003', 'SYN-item-Core');
INSERT INTO torg_threat_perks (threat_id, perk_id) VALUES ('5e000000-000f-4000-8000-000000000003', '<perk:syn-perk-core>');
INSERT INTO torg_threat_special_abilities (threat_id, ability_name, ability_description) VALUES ('5e000000-000f-4000-8000-000000000003', 'SYN ability', 'A synthetic special ability.');

INSERT INTO torg_threat (id, name, clearance_level, "unique", sub_name, quote, text, attr_charisma, attr_dexterity, attr_mind, attr_spirit, attr_strength, move_walk, move_fly, move_swim, tough, shock, wounds, possibilities) VALUES ('5e000000-000f-4000-8000-000000000004', 'SYN-threat-Unassigned', NULL, false, 'Synthetic foe', 'A synthetic quote.', 'Synthetic threat entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', '11', '12', '11', '10', '12', '12', '', '', '13', '12', '4', 'Never');
INSERT INTO torg_threat_cosms (threat_id, cosm) VALUES ('5e000000-000f-4000-8000-000000000004', 'syn-cosm-core');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000004', 'DODGE', '13');
INSERT INTO torg_threat_skills (threat_id, skill, value) VALUES ('5e000000-000f-4000-8000-000000000004', 'FIND', '12');
INSERT INTO torg_threat_equipment (threat_id, item_id) VALUES ('5e000000-000f-4000-8000-000000000004', 'SYN-item-Core');
INSERT INTO torg_threat_perks (threat_id, perk_id) VALUES ('5e000000-000f-4000-8000-000000000004', '<perk:syn-perk-core>');
INSERT INTO torg_threat_special_abilities (threat_id, ability_name, ability_description) VALUES ('5e000000-000f-4000-8000-000000000004', 'SYN ability', 'A synthetic special ability.');
