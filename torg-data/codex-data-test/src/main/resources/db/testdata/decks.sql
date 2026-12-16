-- Decks: a deck of three gated publications, decks of one gated publication, a deck of free and gated cards, and a deck without cards (fail closed).
-- Synthetic test data of codex-data-test (ADR-047): invented names and texts only.

INSERT INTO torg_deck (id, slug, name, deck_type, cosm_slug, cosm_name, display_order) VALUES ('5e000000-0011-4000-8000-000000000001', 'syn-cosm-deck', 'SYN Cosm Deck', 'COSM', 'syn-cosm-aysle', 'SYN-cosm-Aysle', 10);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', '01', 'syn-deck-core', 1);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', '02', 'syn-deck-core', 2);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', '03', 'syn-deck-core', 3);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', '04', 'syn-deck-aysle', 4);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', '05', 'syn-deck-aysle', 5);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', '06', 'syn-deck-aysle', 6);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', 'SYN01', 'syn-deck-booster', 7);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000001', 'SYN02', 'syn-deck-booster', 8);

INSERT INTO torg_deck (id, slug, name, deck_type, cosm_slug, cosm_name, display_order) VALUES ('5e000000-0011-4000-8000-000000000002', 'syn-destiny-deck', 'SYN Destiny Deck', 'DESTINY', 'syn-cosm-core', 'SYN-cosm-Core', 20);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000002', '01', 'syn-deck-core', 1);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000002', '02', 'syn-deck-core', 2);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000002', '03', 'syn-deck-core', 3);

INSERT INTO torg_deck (id, slug, name, deck_type, cosm_slug, cosm_name, display_order) VALUES ('5e000000-0011-4000-8000-000000000003', 'syn-drama-deck', 'SYN Drama Deck', 'DRAMA', 'syn-cosm-core', 'SYN-cosm-Core', 30);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000003', '01', 'syn-deck-core', 1);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000003', '02', 'syn-deck-core', 2);

INSERT INTO torg_deck (id, slug, name, deck_type, cosm_slug, cosm_name, display_order) VALUES ('5e000000-0011-4000-8000-000000000004', 'syn-item-deck', 'SYN Item Deck', 'MAGIC_ITEM', 'syn-cosm-core', 'SYN-cosm-Core', 40);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000004', '01', 'core-rulebook', 1);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000004', '02', 'core-rulebook', 2);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000004', '03', 'sourcebook-aysle', 3);
INSERT INTO torg_deck_card (deck_id, card_code, publication_codex_id, card_order) VALUES ('5e000000-0011-4000-8000-000000000004', '04', 'sourcebook-aysle', 4);

INSERT INTO torg_deck (id, slug, name, deck_type, cosm_slug, cosm_name, display_order) VALUES ('5e000000-0011-4000-8000-000000000005', 'syn-empty-deck', 'SYN Empty Deck', 'INJURY', 'syn-cosm-core', 'SYN-cosm-Core', 50);
