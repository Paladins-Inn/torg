-- Copyright (c) 2026 Roland T. Lichti
-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Removes the records of mcp-seed.sql.
DELETE FROM torg_spell_products WHERE spell_id IN ('6dc00000-0000-4000-8000-000000000002',
                                                   '6dc00000-0000-4000-8000-000000000003');
DELETE FROM torg_spell WHERE id IN ('6dc00000-0000-4000-8000-000000000002', '6dc00000-0000-4000-8000-000000000003');
DELETE FROM torg_publication_product_ids WHERE publication_id = '6dc00000-0000-4000-8000-000000000001';
DELETE FROM torg_publication WHERE id = '6dc00000-0000-4000-8000-000000000001';
