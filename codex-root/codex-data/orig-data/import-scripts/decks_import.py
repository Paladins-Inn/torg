#!/usr/bin/env python3
#
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Imports the proprietary card deck artwork and metadata (ADR-032).

Source: codex-root/codex-data/orig-data/decks/deck_images/<deck-slug>__<publication-codex-id>/*.{webp,jpg}

For every such directory, this script:
  1. validates the directory (exactly one back.webp + back.jpg, every non-back webp has a matching
     jpg, the deck slug is a known deck, the publication codex id exists in torg_publication.csv);
  2. copies every file to
     codex-root/torg-codex/src/main/resources/gated/<publication-codex-id>/decks/<deck-slug>/<lowercased-name>,
     skipping files that are already byte-identical on the destination so re-runs are no-ops;
  3. accumulates card rows, assigns a deck-wide card_order once all of a deck's publications have
     been scanned, and writes the committed torg_deck.csv / torg_deck_card.csv load files.

Deck ids are deterministic (uuid5 over a stable URL), unlike migrate.py's uuid4, so re-running this
script against unchanged source data produces byte-identical CSVs.

Run by hand from anywhere; all paths are resolved relative to this file's location.
"""
import csv
import hashlib
import re
import shutil
import sys
import uuid
from pathlib import Path

CODEX_ROOT = Path(__file__).resolve().parents[3]
SOURCE_DIR = CODEX_ROOT / "codex-data" / "orig-data" / "decks" / "deck_images"
GATED_DIR = CODEX_ROOT / "torg-codex" / "src" / "main" / "resources" / "gated"
LOAD_DIR = CODEX_ROOT / "codex-data" / "src" / "main" / "resources" / "db" / "load"
PUBLICATION_CSV = LOAD_DIR / "torg_publication.csv"
DECK_CSV = LOAD_DIR / "torg_deck.csv"
DECK_CARD_CSV = LOAD_DIR / "torg_deck_card.csv"

DECK_ID_NAMESPACE = "https://torg-codex.com/decks/"

# slug -> (name, deck_type, cosm_slug, cosm_name, display_order)
# Hard-coded rather than derived from the slug: prefix-stripping would mis-handle the compound
# slugs (aysle-magic-items, cyberpapacy-cyberware), the Core Earth special cases (core-drama,
# destiny), and the two cosm-independent decks (cyberdeck-programs, injury).
DECKS = {
    "destiny": ("Core Earth - Destiny Deck", "DESTINY", "core-earth", "Core Earth", 10),
    "core-earth-cosm": ("Core Earth - Cosm Deck", "COSM", "core-earth", "Core Earth", 20),
    "core-drama": ("Core Earth - Drama Deck", "DRAMA", "core-earth", "Core Earth", 30),
    "aysle-cosm": ("Aysle - Cosm Deck", "COSM", "aysle", "Aysle", 20),
    "aysle-drama": ("Aysle - Drama Deck", "DRAMA", "aysle", "Aysle", 30),
    "aysle-magic-items": ("Aysle - Magic Item Deck", "MAGIC_ITEM", "aysle", "Aysle", 40),
    "cyberpapacy-cosm": ("Cyberpapacy - Cosm Deck", "COSM", "cyberpapacy", "Cyberpapacy", 20),
    "cyberpapacy-drama": ("Cyberpapacy - Drama Deck", "DRAMA", "cyberpapacy", "Cyberpapacy", 30),
    "cyberpapacy-cyberware": ("Cyberpapacy - Cyberware Deck", "CYBERWARE", "cyberpapacy", "Cyberpapacy", 40),
    "cyberdeck-programs": ("Cyberpapacy - Cyberdeck Program Deck", "PROGRAM", "cyberpapacy", "Cyberpapacy", 50),
    "living-land-cosm": ("Living Land - Cosm Deck", "COSM", "living-land", "Living Land", 20),
    "living-land-drama": ("Living Land - Drama Deck", "DRAMA", "living-land", "Living Land", 30),
    "nile-empire-cosm": ("Nile Empire - Cosm Deck", "COSM", "nile-empire", "Nile Empire", 20),
    "nile-empire-drama": ("Nile Empire - Drama Deck", "DRAMA", "nile-empire", "Nile Empire", 30),
    "orrorsh-cosm": ("Orrorsh - Cosm Deck", "COSM", "orrorsh", "Orrorsh", 20),
    "orrorsh-drama": ("Orrorsh - Drama Deck", "DRAMA", "orrorsh", "Orrorsh", 30),
    "pan-pacifica-cosm": ("Pan-Pacifica - Cosm Deck", "COSM", "pan-pacifica", "Pan-Pacifica", 20),
    "tharkold-cosm": ("Tharkold - Cosm Deck", "COSM", "tharkold", "Tharkold", 20),
    "tharkold-drama": ("Tharkold - Drama Deck", "DRAMA", "tharkold", "Tharkold", 30),
    "akasha-cosm": ("Akasha - Cosm Deck", "COSM", "akasha", "Akasha", 20),
    "injury": ("Injury Deck", "INJURY", "universal", "Universal", 10),
}

LEADING_DIGITS = re.compile(r"^(\d+)")


def deck_id(slug: str) -> str:
    return str(uuid.uuid5(uuid.NAMESPACE_URL, DECK_ID_NAMESPACE + slug))


def card_sort_key(code: str):
    match = LEADING_DIGITS.match(code)
    if match:
        return (0, int(match.group(1)), code)
    return (1, 0, code)


def load_known_publications() -> set[str]:
    if not PUBLICATION_CSV.exists():
        sys.exit(f"Missing {PUBLICATION_CSV} -- run from a full working copy.")
    with PUBLICATION_CSV.open(newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle, delimiter=";")
        return {row["codex_id"] for row in reader if row.get("codex_id")}


def validate_directory(path: Path) -> list[str]:
    """Returns the sorted, de-duplicated card codes (without extension) of one deck/publication
    directory, excluding the back image, after validating its webp/jpg pairing."""
    webp_stems = {f.stem for f in path.glob("*.webp")}
    jpg_stems = {f.stem for f in path.glob("*.jpg")}
    if webp_stems != jpg_stems:
        only_webp = webp_stems - jpg_stems
        only_jpg = jpg_stems - webp_stems
        sys.exit(f"{path}: webp/jpg mismatch (webp-only={only_webp}, jpg-only={only_jpg})")
    if "back" not in webp_stems:
        sys.exit(f"{path}: missing back.webp/back.jpg")
    return sorted(webp_stems - {"back"})


def copy_if_changed(source: Path, destination: Path) -> bool:
    if destination.exists() and destination.stat().st_size == source.stat().st_size:
        if hashlib.sha256(source.read_bytes()).digest() == hashlib.sha256(destination.read_bytes()).digest():
            return False
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, destination)
    return True


def main() -> None:
    if not SOURCE_DIR.is_dir():
        sys.exit(f"Missing source directory {SOURCE_DIR} -- proprietary assets are not checked out.")
    known_publications = load_known_publications()

    # deck_slug -> list of (card_code, publication_codex_id)
    deck_cards: dict[str, list[tuple[str, str]]] = {}
    copied = 0
    scanned_dirs = 0

    for entry in sorted(SOURCE_DIR.iterdir()):
        if not entry.is_dir() or "__" not in entry.name:
            continue
        deck_slug, publication_codex_id = entry.name.split("__", maxsplit=1)
        if deck_slug not in DECKS:
            sys.exit(f"{entry}: unknown deck slug '{deck_slug}' -- add it to DECKS first.")
        if publication_codex_id not in known_publications:
            sys.exit(f"{entry}: unknown publication codex id '{publication_codex_id}'.")

        codes = validate_directory(entry)
        scanned_dirs += 1

        for stem in codes + ["back"]:
            for ext in ("webp", "jpg"):
                source = entry / f"{stem}.{ext}"
                destination = GATED_DIR / publication_codex_id / "decks" / deck_slug / f"{stem.lower()}.{ext}"
                if copy_if_changed(source, destination):
                    copied += 1

        deck_cards.setdefault(deck_slug, []).extend((code, publication_codex_id) for code in codes)

    missing_decks = DECKS.keys() - deck_cards.keys()
    if missing_decks:
        sys.exit(f"No source directory found for known deck(s): {sorted(missing_decks)}")

    LOAD_DIR.mkdir(parents=True, exist_ok=True)
    with DECK_CSV.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle, delimiter=";")
        writer.writerow(["id", "slug", "name", "deck_type", "cosm_slug", "cosm_name", "display_order"])
        for slug in sorted(DECKS):
            name, deck_type, cosm_slug, cosm_name, display_order = DECKS[slug]
            writer.writerow([deck_id(slug), slug, name, deck_type, cosm_slug, cosm_name, display_order])

    total_cards = 0
    with DECK_CARD_CSV.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle, delimiter=";")
        writer.writerow(["deck_id", "card_code", "publication_codex_id", "card_order"])
        for slug in sorted(DECKS):
            cards = sorted(deck_cards.get(slug, []), key=lambda pair: card_sort_key(pair[0]))
            did = deck_id(slug)
            for order, (code, publication_codex_id) in enumerate(cards, start=1):
                writer.writerow([did, code, publication_codex_id, order])
                total_cards += 1

    print(f"Scanned {scanned_dirs} source directories for {len(DECKS)} decks.")
    print(f"Copied/updated {copied} asset files under {GATED_DIR}.")
    print(f"Wrote {DECK_CSV} ({len(DECKS)} decks) and {DECK_CARD_CSV} ({total_cards} cards).")


if __name__ == "__main__":
    main()
