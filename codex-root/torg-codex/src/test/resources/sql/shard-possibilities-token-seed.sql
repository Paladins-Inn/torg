-- Free-tier Eternity Shard whose "Possibilities" value carries the [possibilities] game token
-- (ShardPossibilitiesTokenTest). Ids use the reserved prefix d7b00000- so the cleanup script finds them.
INSERT INTO torg_shard (id, name, possibilities, tapping_difficulty, text)
VALUES ('d7b00000-000a-4000-8000-000000000001', 'Token Test Shard', '3 [possibilities] (each)', '12', 'Token shard text.');
INSERT INTO torg_shard_products (shard_id, product) VALUES ('d7b00000-000a-4000-8000-000000000001', 'core-rulebook');
