-- Copyright (c) 2026 Roland T. Lichti
-- SPDX-License-Identifier: AGPL-3.0-or-later
--
-- CatalogKeyboardUiIT: 260 free-tier synthetic Eternity Shards, so the shard list has a pager (more than 250 entries)
-- with three pages of 100 entries.
-- Ids use the reserved prefix a11e0000- so the cleanup script finds them.
INSERT INTO torg_shard (id, name, possibilities, tapping_difficulty, text)
SELECT CAST('a11e0000-0018-4000-8000-' || lpad(CAST(n AS text), 12, '0') AS uuid),
       'SYN-UI shard ' || lpad(CAST(n AS text), 3, '0'), '1', '10', 'Synthetic shard text.'
FROM generate_series(1, 260) AS shards(n);
INSERT INTO torg_shard_products (shard_id, product)
SELECT CAST('a11e0000-0018-4000-8000-' || lpad(CAST(n AS text), 12, '0') AS uuid), 'core-rulebook'
FROM generate_series(1, 260) AS shards(n);
