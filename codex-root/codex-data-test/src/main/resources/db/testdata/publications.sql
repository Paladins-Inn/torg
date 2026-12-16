-- Publications: the free tier, Aysle, the products of the library fixtures, a third product, and the sources of the decks.
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.
-- Ulisses publications store no third party either as NULL or as an empty string, like the production data.

INSERT INTO torg_publication (id, codex_id, name, primary_product_id, third_party) VALUES ('5e000000-0001-4000-8000-000000000001', 'core-rulebook', 'SYN Core Rules', 216248, '');
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000001', 216248);
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000001', 269318);
INSERT INTO torg_publication (id, codex_id, name, primary_product_id, third_party) VALUES ('5e000000-0001-4000-8000-000000000002', 'sourcebook-aysle', 'SYN Aysle Sourcebook', 284210, '');
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000002', 284210);
INSERT INTO torg_publication (id, codex_id, name, primary_product_id, third_party) VALUES ('5e000000-0001-4000-8000-000000000003', 'sourcebook-living-land', 'SYN Living Land Sourcebook', 247246, NULL);
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000003', 247246);
INSERT INTO torg_publication (id, codex_id, name, primary_product_id, third_party) VALUES ('5e000000-0001-4000-8000-000000000004', 'syn-third-product', 'SYN Third Product', 990003, 'SYN Third Party Press');
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000004', 990003);
INSERT INTO torg_publication (id, codex_id, name, primary_product_id, third_party) VALUES ('5e000000-0001-4000-8000-000000000005', 'syn-deck-core', 'SYN Deck Core', 990004, NULL);
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000005', 990004);
INSERT INTO torg_publication (id, codex_id, name, primary_product_id, third_party) VALUES ('5e000000-0001-4000-8000-000000000006', 'syn-deck-aysle', 'SYN Deck Aysle', 990005, NULL);
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000006', 990005);
INSERT INTO torg_publication (id, codex_id, name, primary_product_id, third_party) VALUES ('5e000000-0001-4000-8000-000000000007', 'syn-deck-booster', 'SYN Deck Booster', 990006, 'SYN Third Party Press');
INSERT INTO torg_publication_product_ids (publication_id, product_id) VALUES ('5e000000-0001-4000-8000-000000000007', 990006);
