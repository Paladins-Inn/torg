-- Miracles: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_miracle (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-0005-4000-8000-000000000001', 'SYN-miracle-Core', 'α', '11', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic miracle entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_miracle_products (miracle_id, product) VALUES ('5e000000-0005-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_miracle_required_skills (miracle_id, skill, required_value) VALUES ('5e000000-0005-4000-8000-000000000001', 'FAITH', 10);

INSERT INTO torg_miracle (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-0005-4000-8000-000000000002', 'SYN-miracle-Aysle', NULL, '12', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic miracle entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_miracle_products (miracle_id, product) VALUES ('5e000000-0005-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_miracle_products (miracle_id, product) VALUES ('5e000000-0005-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_miracle_required_skills (miracle_id, skill, required_value) VALUES ('5e000000-0005-4000-8000-000000000002', 'FAITH', 11);

INSERT INTO torg_miracle (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-0005-4000-8000-000000000003', 'SYN-miracle-Third', NULL, '13', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic miracle entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_miracle_products (miracle_id, product) VALUES ('5e000000-0005-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_miracle_required_skills (miracle_id, skill, required_value) VALUES ('5e000000-0005-4000-8000-000000000003', 'FAITH', 12);

INSERT INTO torg_miracle (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-0005-4000-8000-000000000004', 'SYN-miracle-Unassigned', NULL, '14', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic miracle entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_miracle_required_skills (miracle_id, skill, required_value) VALUES ('5e000000-0005-4000-8000-000000000004', 'FAITH', 13);
