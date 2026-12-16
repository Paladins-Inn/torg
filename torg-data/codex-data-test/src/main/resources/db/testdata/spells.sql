-- Spells: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_spell (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-000d-4000-8000-000000000001', 'SYN-spell-Core', 'α', '11', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic spell entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_spell_products (spell_id, product) VALUES ('5e000000-000d-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_spell_required_skills (spell_id, skill, required_value) VALUES ('5e000000-000d-4000-8000-000000000001', 'CONJURATION', 10);

INSERT INTO torg_spell (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-000d-4000-8000-000000000002', 'SYN-spell-Aysle', NULL, '12', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic spell entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_spell_products (spell_id, product) VALUES ('5e000000-000d-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_spell_products (spell_id, product) VALUES ('5e000000-000d-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_spell_required_skills (spell_id, skill, required_value) VALUES ('5e000000-000d-4000-8000-000000000002', 'CONJURATION', 11);

INSERT INTO torg_spell (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-000d-4000-8000-000000000003', 'SYN-spell-Third', NULL, '13', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic spell entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_spell_products (spell_id, product) VALUES ('5e000000-000d-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_spell_required_skills (spell_id, skill, required_value) VALUES ('5e000000-000d-4000-8000-000000000003', 'CONJURATION', 12);

INSERT INTO torg_spell (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text) VALUES ('5e000000-000d-4000-8000-000000000004', 'SYN-spell-Unassigned', NULL, '14', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic spell entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>');
INSERT INTO torg_spell_required_skills (spell_id, skill, required_value) VALUES ('5e000000-000d-4000-8000-000000000004', 'CONJURATION', 13);
