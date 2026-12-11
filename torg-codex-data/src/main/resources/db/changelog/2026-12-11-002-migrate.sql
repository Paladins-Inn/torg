-- Migrate phase (ADR-011, ADR-028): backfill torg_item/torg_vehicle price_money and
-- price_influence from the legacy text price column. Idempotent: always re-derives both
-- columns from the still-present price column; a no-op for rows with a blank/absent price.
--
-- price grammar observed in the data: an optional leading integer with an optional K/M
-- (thousand/million) suffix, followed by an optional parenthesized signed integer, e.g.
-- "300 (12)", "2", "(20)", "(+2)", "2K (16)", "10M (30)".

UPDATE torg_item t
SET price_money     = parsed.money,
    price_influence = parsed.influence
FROM (
    SELECT
        id,
        CASE
            WHEN lead_match IS NULL THEN NULL
            ELSE lead_match[1]::bigint *
                 CASE upper(coalesce(lead_match[2], ''))
                     WHEN 'K' THEN 1000
                     WHEN 'M' THEN 1000000
                     ELSE 1
                 END
        END AS money,
        CASE WHEN paren_match IS NULL THEN NULL ELSE paren_match[1]::integer END AS influence
    FROM (
        SELECT
            id,
            regexp_match(price, '^(\d+)([KMkm])?') AS lead_match,
            regexp_match(price, '\(([+-]?\d+)\)')  AS paren_match
        FROM torg_item
        WHERE price IS NOT NULL AND price <> ''
    ) raw
) parsed
WHERE t.id = parsed.id;

UPDATE torg_vehicle t
SET price_money     = parsed.money,
    price_influence = parsed.influence
FROM (
    SELECT
        id,
        CASE
            WHEN lead_match IS NULL THEN NULL
            ELSE lead_match[1]::bigint *
                 CASE upper(coalesce(lead_match[2], ''))
                     WHEN 'K' THEN 1000
                     WHEN 'M' THEN 1000000
                     ELSE 1
                 END
        END AS money,
        CASE WHEN paren_match IS NULL THEN NULL ELSE paren_match[1]::integer END AS influence
    FROM (
        SELECT
            id,
            regexp_match(price, '^(\d+)([KMkm])?') AS lead_match,
            regexp_match(price, '\(([+-]?\d+)\)')  AS paren_match
        FROM torg_vehicle
        WHERE price IS NOT NULL AND price <> ''
    ) raw
) parsed
WHERE t.id = parsed.id;
