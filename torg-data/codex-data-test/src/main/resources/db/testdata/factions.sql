-- Factions: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_faction (id, name, clearance_level, slug, text, cosm, system_name) VALUES ('5e000000-0012-4000-8000-000000000001', 'SYN-faction-Core', NULL, 'syn-faction-core', 'Synthetic faction entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'syn-cosm-core', 'SYN Core Archive');
INSERT INTO torg_faction_products (faction_id, product) VALUES ('5e000000-0012-4000-8000-000000000001', 'core-rulebook');

INSERT INTO torg_faction (id, name, clearance_level, slug, text, cosm, system_name) VALUES ('5e000000-0012-4000-8000-000000000002', 'SYN-faction-Aysle', NULL, 'syn-faction-aysle', 'Synthetic faction entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'syn-cosm-aysle', 'SYN Aysle Archive');
INSERT INTO torg_faction_products (faction_id, product) VALUES ('5e000000-0012-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_faction_products (faction_id, product) VALUES ('5e000000-0012-4000-8000-000000000002', 'syn-third-product');

INSERT INTO torg_faction (id, name, clearance_level, slug, text, cosm, system_name) VALUES ('5e000000-0012-4000-8000-000000000003', 'SYN-faction-Third', NULL, 'syn-faction-third', 'Synthetic faction entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'syn-cosm-third', 'SYN Third Archive');
INSERT INTO torg_faction_products (faction_id, product) VALUES ('5e000000-0012-4000-8000-000000000003', 'syn-third-product');

INSERT INTO torg_faction (id, name, clearance_level, slug, text, cosm, system_name) VALUES ('5e000000-0012-4000-8000-000000000004', 'SYN-faction-Unassigned', NULL, 'syn-faction-unassigned', 'Synthetic faction entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'syn-cosm-core', 'SYN Unassigned Archive');
