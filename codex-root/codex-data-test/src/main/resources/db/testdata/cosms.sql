-- Cosms: one per ownership variant, world laws with gated passages.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_cosm (id, name, slug, clearance_level, text, world_laws) VALUES ('5e000000-0003-4000-8000-000000000001', 'SYN-cosm-Core', 'syn-cosm-core', NULL, 'Synthetic cosm entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic world laws. <IF:sourcebook-aysle>SYN-WORLD-LAWS-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-WORLD-LAWS-TEASER</IF>');
INSERT INTO torg_cosm_products (cosm_id, product) VALUES ('5e000000-0003-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000001', 'MAGIC', 10);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000001', 'SOCIAL', 11);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000001', 'SPIRIT', 9);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000001', 'TECH', 12);

INSERT INTO torg_cosm (id, name, slug, clearance_level, text, world_laws) VALUES ('5e000000-0003-4000-8000-000000000002', 'SYN-cosm-Aysle', 'syn-cosm-aysle', NULL, 'Synthetic cosm entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic world laws. <IF:sourcebook-aysle>SYN-WORLD-LAWS-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-WORLD-LAWS-TEASER</IF>');
INSERT INTO torg_cosm_products (cosm_id, product) VALUES ('5e000000-0003-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_cosm_products (cosm_id, product) VALUES ('5e000000-0003-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000002', 'MAGIC', 11);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000002', 'SOCIAL', 12);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000002', 'SPIRIT', 10);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000002', 'TECH', 13);

INSERT INTO torg_cosm (id, name, slug, clearance_level, text, world_laws) VALUES ('5e000000-0003-4000-8000-000000000003', 'SYN-cosm-Third', 'syn-cosm-third', NULL, 'Synthetic cosm entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic world laws. <IF:sourcebook-aysle>SYN-WORLD-LAWS-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-WORLD-LAWS-TEASER</IF>');
INSERT INTO torg_cosm_products (cosm_id, product) VALUES ('5e000000-0003-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000003', 'MAGIC', 12);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000003', 'SOCIAL', 13);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000003', 'SPIRIT', 11);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000003', 'TECH', 14);

INSERT INTO torg_cosm (id, name, slug, clearance_level, text, world_laws) VALUES ('5e000000-0003-4000-8000-000000000004', 'SYN-cosm-Unassigned', 'syn-cosm-unassigned', NULL, 'Synthetic cosm entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic world laws. <IF:sourcebook-aysle>SYN-WORLD-LAWS-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-WORLD-LAWS-TEASER</IF>');
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000004', 'MAGIC', 13);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000004', 'SOCIAL', 14);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000004', 'SPIRIT', 12);
INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) VALUES ('5e000000-0003-4000-8000-000000000004', 'TECH', 15);
