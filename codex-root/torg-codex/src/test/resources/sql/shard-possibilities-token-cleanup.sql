DELETE FROM torg_shard_products WHERE CAST(shard_id AS text) LIKE 'd7b00000-%';
DELETE FROM torg_shard_cosms WHERE CAST(shard_id AS text) LIKE 'd7b00000-%';
DELETE FROM torg_shard WHERE CAST(id AS text) LIKE 'd7b00000-%';
