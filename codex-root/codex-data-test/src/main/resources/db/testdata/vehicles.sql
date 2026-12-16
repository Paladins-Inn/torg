-- Vehicles: one per ownership variant, armed with the free item.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_vehicle (id, name, clearance_level, type, axiom_tech, "unique", speed, speed_value, speed_mod, size, passengers, maneuver_rating, wounds, tough, price, text, price_money, price_influence) VALUES ('5e000000-0010-4000-8000-000000000001', 'SYN-vehicle-Core', NULL, 'LAND_VEHICLE', '19', false, '11', '11', '', 'LARGE', '3', '-1', '3', '16 (1)', '10000 (13)', 'Synthetic vehicle entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 10000, 13);
INSERT INTO torg_vehicle_products (vehicle_id, product) VALUES ('5e000000-0010-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_vehicle_cosms (vehicle_id, cosm) VALUES ('5e000000-0010-4000-8000-000000000001', 'syn-cosm-core');
INSERT INTO torg_vehicle_weaponry (vehicle_id, weapon_id, ammo, amount) VALUES ('5e000000-0010-4000-8000-000000000001', '5e000000-0004-4000-8000-000000000001', '10', '1');

INSERT INTO torg_vehicle (id, name, clearance_level, type, axiom_tech, "unique", speed, speed_value, speed_mod, size, passengers, maneuver_rating, wounds, tough, price, text, price_money, price_influence) VALUES ('5e000000-0010-4000-8000-000000000002', 'SYN-vehicle-Aysle', NULL, 'AIRCRAFT', '20', false, '12', '12', '', 'LARGE', '4', '-1', '4', '17 (2)', '20000 (14)', 'Synthetic vehicle entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 20000, 14);
INSERT INTO torg_vehicle_products (vehicle_id, product) VALUES ('5e000000-0010-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_vehicle_products (vehicle_id, product) VALUES ('5e000000-0010-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_vehicle_cosms (vehicle_id, cosm) VALUES ('5e000000-0010-4000-8000-000000000002', 'syn-cosm-core');
INSERT INTO torg_vehicle_cosms (vehicle_id, cosm) VALUES ('5e000000-0010-4000-8000-000000000002', 'syn-cosm-aysle');
INSERT INTO torg_vehicle_weaponry (vehicle_id, weapon_id, ammo, amount) VALUES ('5e000000-0010-4000-8000-000000000002', '5e000000-0004-4000-8000-000000000001', '10', '1');

INSERT INTO torg_vehicle (id, name, clearance_level, type, axiom_tech, "unique", speed, speed_value, speed_mod, size, passengers, maneuver_rating, wounds, tough, price, text, price_money, price_influence) VALUES ('5e000000-0010-4000-8000-000000000003', 'SYN-vehicle-Third', NULL, 'WATER_VEHICLE', '21', false, '13', '13', '', 'LARGE', '5', '-1', '5', '18 (3)', '30000 (15)', 'Synthetic vehicle entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 30000, 15);
INSERT INTO torg_vehicle_products (vehicle_id, product) VALUES ('5e000000-0010-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_vehicle_cosms (vehicle_id, cosm) VALUES ('5e000000-0010-4000-8000-000000000003', 'syn-cosm-third');
INSERT INTO torg_vehicle_weaponry (vehicle_id, weapon_id, ammo, amount) VALUES ('5e000000-0010-4000-8000-000000000003', '5e000000-0004-4000-8000-000000000001', '10', '1');

INSERT INTO torg_vehicle (id, name, clearance_level, type, axiom_tech, "unique", speed, speed_value, speed_mod, size, passengers, maneuver_rating, wounds, tough, price, text, price_money, price_influence) VALUES ('5e000000-0010-4000-8000-000000000004', 'SYN-vehicle-Unassigned', NULL, 'LAND_VEHICLE', '22', false, '14', '14', '', 'LARGE', '6', '-1', '6', '19 (4)', '40000 (16)', 'Synthetic vehicle entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 40000, 16);
INSERT INTO torg_vehicle_cosms (vehicle_id, cosm) VALUES ('5e000000-0010-4000-8000-000000000004', 'syn-cosm-core');
INSERT INTO torg_vehicle_weaponry (vehicle_id, weapon_id, ammo, amount) VALUES ('5e000000-0010-4000-8000-000000000004', '5e000000-0004-4000-8000-000000000001', '10', '1');
