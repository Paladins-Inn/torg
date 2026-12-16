-- Tags: a root, a child, and an unused tag; assignments to free and gated entries.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_tag (id, name, clearance_level, parent_id) VALUES ('5e000000-0002-4000-8000-000000000001', 'SYN-tag-Root', NULL, NULL);
INSERT INTO torg_tag (id, name, clearance_level, parent_id) VALUES ('5e000000-0002-4000-8000-000000000002', 'SYN-tag-Child', NULL, '5e000000-0002-4000-8000-000000000001');
INSERT INTO torg_tag (id, name, clearance_level, parent_id) VALUES ('5e000000-0002-4000-8000-000000000003', 'SYN-tag-Unused', NULL, NULL);
INSERT INTO torg_entry_tag (entry_id, entry_area, tag_id) VALUES ('5e000000-000d-4000-8000-000000000001', 'SPELL', '5e000000-0002-4000-8000-000000000002');
INSERT INTO torg_entry_tag (entry_id, entry_area, tag_id) VALUES ('5e000000-000d-4000-8000-000000000002', 'SPELL', '5e000000-0002-4000-8000-000000000002');
INSERT INTO torg_entry_tag (entry_id, entry_area, tag_id) VALUES ('5e000000-0007-4000-8000-000000000003', 'PERK', '5e000000-0002-4000-8000-000000000002');
INSERT INTO torg_entry_tag (entry_id, entry_area, tag_id) VALUES ('5e000000-0004-4000-8000-000000000001', 'ITEM', '5e000000-0002-4000-8000-000000000001');
INSERT INTO torg_entry_tag (entry_id, entry_area, tag_id) VALUES ('5e000000-000f-4000-8000-000000000002', 'THREAT', '5e000000-0002-4000-8000-000000000001');
