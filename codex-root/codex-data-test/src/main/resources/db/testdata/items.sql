-- Items: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_item (id, name, clearance_level, type, axiom_tech, axiom_magic, price, bonus, ammo, range, features, additional_features, text, price_money, price_influence) VALUES ('5e000000-0004-4000-8000-000000000001', 'SYN-item-Core', 'α', 'MELEE_WEAPON', '11', '', '100 (6)', '1', '', '', '', '', 'Synthetic item entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 100, 6);
INSERT INTO torg_item_products (item_id, product) VALUES ('5e000000-0004-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_item_cosms (item_id, cosm) VALUES ('5e000000-0004-4000-8000-000000000001', 'syn-cosm-core');

INSERT INTO torg_item (id, name, clearance_level, type, axiom_tech, axiom_magic, price, bonus, ammo, range, features, additional_features, text, price_money, price_influence) VALUES ('5e000000-0004-4000-8000-000000000002', 'SYN-item-Aysle', NULL, 'FIREARM', '12', '', '200 (7)', '2', '', '', '', '', 'Synthetic item entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 200, 7);
INSERT INTO torg_item_products (item_id, product) VALUES ('5e000000-0004-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_item_products (item_id, product) VALUES ('5e000000-0004-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_item_cosms (item_id, cosm) VALUES ('5e000000-0004-4000-8000-000000000002', 'syn-cosm-core');
INSERT INTO torg_item_cosms (item_id, cosm) VALUES ('5e000000-0004-4000-8000-000000000002', 'syn-cosm-aysle');

INSERT INTO torg_item (id, name, clearance_level, type, axiom_tech, axiom_magic, price, bonus, ammo, range, features, additional_features, text, price_money, price_influence) VALUES ('5e000000-0004-4000-8000-000000000003', 'SYN-item-Third', NULL, 'ARMOR', '13', '', '300 (8)', '3', '', '', '', '', 'Synthetic item entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 300, 8);
INSERT INTO torg_item_products (item_id, product) VALUES ('5e000000-0004-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_item_cosms (item_id, cosm) VALUES ('5e000000-0004-4000-8000-000000000003', 'syn-cosm-third');

INSERT INTO torg_item (id, name, clearance_level, type, axiom_tech, axiom_magic, price, bonus, ammo, range, features, additional_features, text, price_money, price_influence) VALUES ('5e000000-0004-4000-8000-000000000004', 'SYN-item-Unassigned', NULL, 'GENERAL_GEAR', '14', '', '400 (9)', '4', '', '', '', '', 'Synthetic item entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 400, 9);
INSERT INTO torg_item_cosms (item_id, cosm) VALUES ('5e000000-0004-4000-8000-000000000004', 'syn-cosm-core');
