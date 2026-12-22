/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

/**
 * The single place that knows where a deck's card art lives, on the classpath and over HTTP
 * (ADR-032, ADR-031).
 *
 * <p>Layout: {@code <classpath-root>gated/<publicationCodexId>/decks/<deckSlug>/<fileName>},
 * mirroring every other gated asset. {@code fileName} must already be the lowercased asset file
 * name ({@link DeckCard#assetFileName()}) -- {@code GatedResourceController}'s path allow-list
 * rejects uppercase segments.
 */
public final class DeckArchiveLayout {

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private DeckArchiveLayout() {
    }

    /**
     * The classpath-relative path of a deck asset, for {@code ClassPathResource} lookups.
     *
     * @param publicationCodexId the owning publication's codex id
     * @param deckSlug           the deck's slug
     * @param fileName           the lowercased file name, with extension (e.g. {@code "01.webp"})
     * @return the classpath-relative path
     */
    public static String classpathAssetPath(
            final String publicationCodexId, final String deckSlug, final String fileName) {
        return "gated/" + publicationCodexId + "/decks/" + deckSlug + "/" + fileName;
    }

    /**
     * The public {@code /gated/**} URL of a deck asset. Only {@code .webp} file names resolve
     * through {@code GatedResourceController}'s own allow-list; {@code .jpg} card art is never
     * individually addressable this way, only inside an on-the-fly archive.
     *
     * @param publicationCodexId the owning publication's codex id
     * @param deckSlug           the deck's slug
     * @param fileName           the lowercased file name, with extension
     * @return the gated asset URL
     */
    public static String gatedUrl(final String publicationCodexId, final String deckSlug, final String fileName) {
        return "/gated/" + publicationCodexId + "/decks/" + deckSlug + "/" + fileName;
    }

    /**
     * The lowercased asset file name of a card, with the given extension.
     *
     * @param card      the card
     * @param extension the file extension, without a leading dot (e.g. {@code "webp"})
     * @return the lowercased file name
     */
    public static String cardAssetFileName(final DeckCard card, final String extension) {
        return card.assetFileName() + "." + extension;
    }

    /**
     * The deck's back-image file name, with the given extension.
     *
     * @param extension the file extension, without a leading dot
     * @return the back-image file name
     */
    public static String backAssetFileName(final String extension) {
        return "back." + extension;
    }
}
