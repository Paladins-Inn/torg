-- Copyright (c) 2026 Roland T. Lichti
-- SPDX-License-Identifier: AGPL-3.0-or-later
--
-- CatalogKeyboardUiIT: removes the shards of catalog-keyboard-ui-seed.sql.
DELETE FROM torg_shard_products WHERE CAST(shard_id AS text) LIKE 'a11e0000-%';
DELETE FROM torg_shard_cosms WHERE CAST(shard_id AS text) LIKE 'a11e0000-%';
DELETE FROM torg_shard WHERE CAST(id AS text) LIKE 'a11e0000-%';
