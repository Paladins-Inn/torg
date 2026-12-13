-- Five free-tier Eternity Shards, each with product and cosm rows in both EAGER element collections
-- (ReaderLoadProtectionTest). Ids use the reserved prefix d7b10000- so the cleanup script finds them.
INSERT INTO torg_shard (id, name, possibilities, tapping_difficulty, text)
VALUES ('d7b10000-000a-4000-8000-000000000001', 'Load Test Shard 1', '1', '10', 'Load shard text.'),
       ('d7b10000-000a-4000-8000-000000000002', 'Load Test Shard 2', '2', '10', 'Load shard text.'),
       ('d7b10000-000a-4000-8000-000000000003', 'Load Test Shard 3', '3', '10', 'Load shard text.'),
       ('d7b10000-000a-4000-8000-000000000004', 'Load Test Shard 4', '4', '10', 'Load shard text.'),
       ('d7b10000-000a-4000-8000-000000000005', 'Load Test Shard 5', '5', '10', 'Load shard text.');
INSERT INTO torg_shard_products (shard_id, product)
VALUES ('d7b10000-000a-4000-8000-000000000001', 'core-rulebook'),
       ('d7b10000-000a-4000-8000-000000000002', 'core-rulebook'),
       ('d7b10000-000a-4000-8000-000000000003', 'core-rulebook'),
       ('d7b10000-000a-4000-8000-000000000004', 'core-rulebook'),
       ('d7b10000-000a-4000-8000-000000000005', 'core-rulebook');
INSERT INTO torg_shard_cosms (shard_id, cosm)
VALUES ('d7b10000-000a-4000-8000-000000000001', 'core-earth'),
       ('d7b10000-000a-4000-8000-000000000002', 'core-earth'),
       ('d7b10000-000a-4000-8000-000000000003', 'core-earth'),
       ('d7b10000-000a-4000-8000-000000000004', 'core-earth'),
       ('d7b10000-000a-4000-8000-000000000005', 'core-earth');
