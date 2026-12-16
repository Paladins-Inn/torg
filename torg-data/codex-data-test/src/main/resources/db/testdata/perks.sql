-- Perk groups and perks: one per ownership variant. A group holds exactly the union of the products of its perks.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_perk (id, name, clearance_level, contradiction, perk_group, prerequisites, text) VALUES ('5e000000-0007-4000-8000-000000000001', 'SYN-perk-Core', 'α', false, 'syn-perk-group-core', 'Synthetic prerequisite.', 'Synthetic perk entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_perk_products (perk_id, product) VALUES ('5e000000-0007-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_perk_cosms (perk_id, cosm) VALUES ('5e000000-0007-4000-8000-000000000001', 'syn-cosm-core');

INSERT INTO torg_perk (id, name, clearance_level, contradiction, perk_group, prerequisites, text) VALUES ('5e000000-0007-4000-8000-000000000002', 'SYN-perk-Aysle', NULL, true, 'syn-perk-group-core', 'Synthetic prerequisite.', 'Synthetic perk entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_perk_products (perk_id, product) VALUES ('5e000000-0007-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_perk_products (perk_id, product) VALUES ('5e000000-0007-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_perk_cosms (perk_id, cosm) VALUES ('5e000000-0007-4000-8000-000000000002', 'syn-cosm-core');
INSERT INTO torg_perk_cosms (perk_id, cosm) VALUES ('5e000000-0007-4000-8000-000000000002', 'syn-cosm-aysle');

INSERT INTO torg_perk (id, name, clearance_level, contradiction, perk_group, prerequisites, text) VALUES ('5e000000-0007-4000-8000-000000000003', 'SYN-perk-Third', NULL, false, 'syn-perk-group-third', 'Synthetic prerequisite.', 'Synthetic perk entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_perk_products (perk_id, product) VALUES ('5e000000-0007-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_perk_cosms (perk_id, cosm) VALUES ('5e000000-0007-4000-8000-000000000003', 'syn-cosm-third');

INSERT INTO torg_perk (id, name, clearance_level, contradiction, perk_group, prerequisites, text) VALUES ('5e000000-0007-4000-8000-000000000004', 'SYN-perk-Unassigned', NULL, false, 'syn-perk-group-unassigned', 'Synthetic prerequisite.', 'Synthetic perk entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_perk_cosms (perk_id, cosm) VALUES ('5e000000-0007-4000-8000-000000000004', 'syn-cosm-core');

INSERT INTO torg_perk (id, name, clearance_level, contradiction, perk_group, prerequisites, text) VALUES ('5e000000-0007-4000-8000-000000000005', 'SYN-perk-Aysle-Member', NULL, false, 'syn-perk-group-aysle', '', 'Synthetic perk entry (Aysle member). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_perk_products (perk_id, product) VALUES ('5e000000-0007-4000-8000-000000000005', 'sourcebook-aysle');
INSERT INTO torg_perk_products (perk_id, product) VALUES ('5e000000-0007-4000-8000-000000000005', 'syn-third-product');
INSERT INTO torg_perk_cosms (perk_id, cosm) VALUES ('5e000000-0007-4000-8000-000000000005', 'syn-cosm-aysle');

INSERT INTO torg_perk_group (id, name, clearance_level, text, infos) VALUES ('5e000000-0008-4000-8000-000000000001', 'SYN-perk-group-Core', NULL, 'Synthetic perk-group entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic group information.');
INSERT INTO torg_perk_group_products (group_id, product) VALUES ('5e000000-0008-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_perk_group_products (group_id, product) VALUES ('5e000000-0008-4000-8000-000000000001', 'sourcebook-aysle');
INSERT INTO torg_perk_group_products (group_id, product) VALUES ('5e000000-0008-4000-8000-000000000001', 'syn-third-product');

INSERT INTO torg_perk_group (id, name, clearance_level, text, infos) VALUES ('5e000000-0008-4000-8000-000000000002', 'SYN-perk-group-Aysle', NULL, 'Synthetic perk-group entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic group information.');
INSERT INTO torg_perk_group_products (group_id, product) VALUES ('5e000000-0008-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_perk_group_products (group_id, product) VALUES ('5e000000-0008-4000-8000-000000000002', 'syn-third-product');

INSERT INTO torg_perk_group (id, name, clearance_level, text, infos) VALUES ('5e000000-0008-4000-8000-000000000003', 'SYN-perk-group-Third', NULL, 'Synthetic perk-group entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic group information.');
INSERT INTO torg_perk_group_products (group_id, product) VALUES ('5e000000-0008-4000-8000-000000000003', 'syn-third-product');

INSERT INTO torg_perk_group (id, name, clearance_level, text, infos) VALUES ('5e000000-0008-4000-8000-000000000004', 'SYN-perk-group-Unassigned', NULL, 'Synthetic perk-group entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic group information.');
