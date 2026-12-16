-- Miracle-lists: one per ownership variant, with free and gated members.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_miracle_list (id, name, clearance_level, text, notes, disable_if) VALUES ('5e000000-0006-4000-8000-000000000001', 'SYN-miracle-list-Core', NULL, 'Synthetic miracle-list entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic notes.', NULL);
INSERT INTO torg_miracle_list_products (list_id, product) VALUES ('5e000000-0006-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_miracle_list_cosms (list_id, cosm) VALUES ('5e000000-0006-4000-8000-000000000001', 'syn-cosm-core');
INSERT INTO torg_miracle_list_unlocking_perks (list_id, perk_slug) VALUES ('5e000000-0006-4000-8000-000000000001', 'syn-perk-core');
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order) VALUES ('5e000000-0006-4000-8000-000000000001', '5e000000-0005-4000-8000-000000000001', 1);
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order) VALUES ('5e000000-0006-4000-8000-000000000001', '5e000000-0005-4000-8000-000000000002', 2);

INSERT INTO torg_miracle_list (id, name, clearance_level, text, notes, disable_if) VALUES ('5e000000-0006-4000-8000-000000000002', 'SYN-miracle-list-Aysle', NULL, 'Synthetic miracle-list entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic notes.', NULL);
INSERT INTO torg_miracle_list_products (list_id, product) VALUES ('5e000000-0006-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_miracle_list_products (list_id, product) VALUES ('5e000000-0006-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_miracle_list_cosms (list_id, cosm) VALUES ('5e000000-0006-4000-8000-000000000002', 'syn-cosm-core');
INSERT INTO torg_miracle_list_cosms (list_id, cosm) VALUES ('5e000000-0006-4000-8000-000000000002', 'syn-cosm-aysle');
INSERT INTO torg_miracle_list_unlocking_perks (list_id, perk_slug) VALUES ('5e000000-0006-4000-8000-000000000002', 'syn-perk-core');
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order) VALUES ('5e000000-0006-4000-8000-000000000002', '5e000000-0005-4000-8000-000000000002', 1);
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order) VALUES ('5e000000-0006-4000-8000-000000000002', '5e000000-0005-4000-8000-000000000003', 2);

INSERT INTO torg_miracle_list (id, name, clearance_level, text, notes, disable_if) VALUES ('5e000000-0006-4000-8000-000000000003', 'SYN-miracle-list-Third', NULL, 'Synthetic miracle-list entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic notes.', NULL);
INSERT INTO torg_miracle_list_products (list_id, product) VALUES ('5e000000-0006-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_miracle_list_cosms (list_id, cosm) VALUES ('5e000000-0006-4000-8000-000000000003', 'syn-cosm-third');
INSERT INTO torg_miracle_list_unlocking_perks (list_id, perk_slug) VALUES ('5e000000-0006-4000-8000-000000000003', 'syn-perk-core');
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order) VALUES ('5e000000-0006-4000-8000-000000000003', '5e000000-0005-4000-8000-000000000003', 1);

INSERT INTO torg_miracle_list (id, name, clearance_level, text, notes, disable_if) VALUES ('5e000000-0006-4000-8000-000000000004', 'SYN-miracle-list-Unassigned', NULL, 'Synthetic miracle-list entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic notes.', NULL);
INSERT INTO torg_miracle_list_cosms (list_id, cosm) VALUES ('5e000000-0006-4000-8000-000000000004', 'syn-cosm-core');
INSERT INTO torg_miracle_list_unlocking_perks (list_id, perk_slug) VALUES ('5e000000-0006-4000-8000-000000000004', 'syn-perk-core');
INSERT INTO torg_miracle_list_entries (list_id, miracle_id, entry_order) VALUES ('5e000000-0006-4000-8000-000000000004', '5e000000-0005-4000-8000-000000000001', 1);
