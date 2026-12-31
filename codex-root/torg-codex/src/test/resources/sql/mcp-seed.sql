-- Copyright (c) 2026 Roland T. Lichti
-- SPDX-License-Identifier: AGPL-3.0-or-later
-- CodexMcpIT (ADR-070): a synthetic publication of the DriveThruRPG product 216248 of the WireMock library, a
-- free-tier spell with a passage gated by that publication, and a spell of that publication only.
INSERT INTO torg_publication (id, codex_id, name, primary_product_id)
VALUES ('6dc00000-0000-4000-8000-000000000001', 'mcp-owned', 'SYN MCP owned', 216248);
INSERT INTO torg_publication_product_ids (publication_id, product_id)
VALUES ('6dc00000-0000-4000-8000-000000000001', 216248);
INSERT INTO torg_spell (id, name, text)
VALUES ('6dc00000-0000-4000-8000-000000000002', 'SYN MCP gated spell',
        'Base. <IF:mcp-owned>Owned passage.</IF><IF:!mcp-owned>Alternative.</IF>');
INSERT INTO torg_spell_products (spell_id, product) VALUES ('6dc00000-0000-4000-8000-000000000002', 'core-rulebook');
INSERT INTO torg_spell (id, name, text)
VALUES ('6dc00000-0000-4000-8000-000000000003', 'SYN MCP owned spell', 'Owned text.');
INSERT INTO torg_spell_products (spell_id, product) VALUES ('6dc00000-0000-4000-8000-000000000003', 'mcp-owned');
