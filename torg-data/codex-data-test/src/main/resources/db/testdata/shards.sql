-- Shards: one per ownership variant.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_shard (id, name, clearance_level, possibilities, tapping_difficulty, purpose, text, powers, restrictions) VALUES ('5e000000-000c-4000-8000-000000000001', 'SYN-shard-Core', NULL, '6', '11', 'Synthetic purpose.', 'Synthetic shard entry (Core). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic powers.', 'Synthetic restrictions.');
INSERT INTO torg_shard_products (shard_id, product) VALUES ('5e000000-000c-4000-8000-000000000001', 'core-rulebook');
INSERT INTO torg_shard_cosms (shard_id, cosm) VALUES ('5e000000-000c-4000-8000-000000000001', 'syn-cosm-core');

INSERT INTO torg_shard (id, name, clearance_level, possibilities, tapping_difficulty, purpose, text, powers, restrictions) VALUES ('5e000000-000c-4000-8000-000000000002', 'SYN-shard-Aysle', NULL, '7', '12', 'Synthetic purpose.', 'Synthetic shard entry (Aysle). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic powers.', 'Synthetic restrictions.');
INSERT INTO torg_shard_products (shard_id, product) VALUES ('5e000000-000c-4000-8000-000000000002', 'sourcebook-aysle');
INSERT INTO torg_shard_products (shard_id, product) VALUES ('5e000000-000c-4000-8000-000000000002', 'syn-third-product');
INSERT INTO torg_shard_cosms (shard_id, cosm) VALUES ('5e000000-000c-4000-8000-000000000002', 'syn-cosm-core');
INSERT INTO torg_shard_cosms (shard_id, cosm) VALUES ('5e000000-000c-4000-8000-000000000002', 'syn-cosm-aysle');

INSERT INTO torg_shard (id, name, clearance_level, possibilities, tapping_difficulty, purpose, text, powers, restrictions) VALUES ('5e000000-000c-4000-8000-000000000003', 'SYN-shard-Third', NULL, '8', '13', 'Synthetic purpose.', 'Synthetic shard entry (Third). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic powers.', 'Synthetic restrictions.');
INSERT INTO torg_shard_products (shard_id, product) VALUES ('5e000000-000c-4000-8000-000000000003', 'syn-third-product');
INSERT INTO torg_shard_cosms (shard_id, cosm) VALUES ('5e000000-000c-4000-8000-000000000003', 'syn-cosm-third');

INSERT INTO torg_shard (id, name, clearance_level, possibilities, tapping_difficulty, purpose, text, powers, restrictions) VALUES ('5e000000-000c-4000-8000-000000000004', 'SYN-shard-Unassigned', NULL, '9', '14', 'Synthetic purpose.', 'Synthetic shard entry (Unassigned). <IF:sourcebook-aysle>SYN-AYSLE-OWNER-ONLY</IF><IF:!sourcebook-aysle>SYN-AYSLE-TEASER</IF> <IF:syn-third-product>SYN-THIRD-OWNER-ONLY</IF><IF:!syn-third-product>SYN-THIRD-TEASER</IF>', 'Synthetic powers.', 'Synthetic restrictions.');
INSERT INTO torg_shard_cosms (shard_id, cosm) VALUES ('5e000000-000c-4000-8000-000000000004', 'syn-cosm-core');
