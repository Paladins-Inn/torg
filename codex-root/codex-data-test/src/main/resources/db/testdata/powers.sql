-- Powers: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_power (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text, enhancements, limitations) VALUES ('5e000000-0009-4000-8000-000000000001', 'SYN-power-Core', 'α', '11', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic power entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic enhancement.', 'Synthetic limitation.');
INSERT INTO torg_power_products (power_id, product) VALUES ('5e000000-0009-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_power_required_skills (power_id, skill, required_value) VALUES ('5e000000-0009-4000-8000-000000000001', 'TELEPATHY', 10);

INSERT INTO torg_power (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text, enhancements, limitations) VALUES ('5e000000-0009-4000-8000-000000000002', 'SYN-power-Aysle', NULL, '12', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic power entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic enhancement.', 'Synthetic limitation.');
INSERT INTO torg_power_products (power_id, product) VALUES ('5e000000-0009-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_power_products (power_id, product) VALUES ('5e000000-0009-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_power_required_skills (power_id, skill, required_value) VALUES ('5e000000-0009-4000-8000-000000000002', 'TELEPATHY', 11);

INSERT INTO torg_power (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text, enhancements, limitations) VALUES ('5e000000-0009-4000-8000-000000000003', 'SYN-power-Third', NULL, '13', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic power entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic enhancement.', 'Synthetic limitation.');
INSERT INTO torg_power_products (power_id, product) VALUES ('5e000000-0009-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_power_required_skills (power_id, skill, required_value) VALUES ('5e000000-0009-4000-8000-000000000003', 'TELEPATHY', 12);

INSERT INTO torg_power (id, name, clearance_level, axiom, casting_time, dn_level, dn_text, range, duration, text, enhancements, limitations) VALUES ('5e000000-0009-4000-8000-000000000004', 'SYN-power-Unassigned', NULL, '14', '1 action', 'STANDARD', '', '10 meters', 'Instant', 'Synthetic power entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic enhancement.', 'Synthetic limitation.');
INSERT INTO torg_power_required_skills (power_id, skill, required_value) VALUES ('5e000000-0009-4000-8000-000000000004', 'TELEPATHY', 13);
