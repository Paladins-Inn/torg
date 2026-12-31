/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.UUID;

/**
 * The results of the MCP tools of the Torg Codex that the REST API has no DTO for (ADR-070). Catalog content inside
 * them is always a summary or detail DTO of the REST API, censored for the caller. Every reading result names the
 * state of the library of the caller in {@code ownership}: {@code free}, {@code owned}, {@code loading} (the free tier
 * while the library of a profile loads), or {@code unavailable}.
 */
public final class CodexMcpResults {
    private CodexMcpResults() {
    }

    /**
     * The summaries of a catalog area.
     *
     * @param area      the area.
     * @param ownership the state of the library of the caller.
     * @param entries   the summary DTOs of the REST API.
     */
    public record CatalogList(String area, String ownership, List<?> entries) {
    }

    /**
     * One catalog entry.
     *
     * @param area      the area.
     * @param access    {@code granted} with the detail DTO, or {@code teaser} with the purchase teaser.
     * @param ownership the state of the library of the caller.
     * @param entry     the censored detail DTO or the teaser DTO of the REST API.
     */
    public record CatalogEntry(String area, String access, String ownership, Object entry) {
    }

    /**
     * The filtered entries of a catalog area, as the reader pages list them.
     *
     * @param area      the area.
     * @param ownership the state of the library of the caller.
     * @param total     the number of readable entries of the area.
     * @param entries   the matching entries.
     */
    public record Browse(String area, String ownership, int total, List<BrowseEntry> entries) {
    }

    /**
     * An entry of a browse result.
     *
     * @param id   the id.
     * @param name the name.
     * @param slug the canonical slug of its reader page.
     */
    public record BrowseEntry(UUID id, String name, String slug) {
    }

    /**
     * The overview of the catalog for the caller.
     *
     * @param ownership          the state of the library of the caller.
     * @param categories         the readable entries per area.
     * @param ownedPublications  the owned publications.
     * @param missingPublications the publications that the caller does not own.
     * @param unlockedPercentage the share of the unlocked content in percent.
     */
    public record Overview(String ownership, List<Category> categories, List<PublicationRef> ownedPublications,
                           List<PublicationRef> missingPublications, double unlockedPercentage) {
    }

    /**
     * The readable entries of an area.
     *
     * @param area       the area.
     * @param accessibleCount the number of readable entries.
     */
    public record Category(String area, int accessibleCount) {
    }

    /**
     * A publication.
     *
     * @param id      the id.
     * @param codexId the codex id, which the conditional blocks of the markup name.
     * @param name    the name.
     */
    public record PublicationRef(UUID id, String codexId, String name) {
    }

    /**
     * The owned publications of the caller.
     *
     * @param ownership the state of the library of the caller.
     * @param codexIds  the codex ids of the owned publications, the free tier included.
     */
    public record MyPublications(String ownership, List<String> codexIds) {
    }

    /**
     * A card deck.
     *
     * @param id    the id.
     * @param slug  the slug.
     * @param name  the name.
     * @param type  the type.
     * @param cosm  the slug of the cosm.
     * @param cards the number of cards.
     */
    public record DeckSummary(UUID id, String slug, String name, String type, String cosm, int cards) {
    }

    /**
     * A card of a deck.
     *
     * @param code        the code of the card.
     * @param publication the codex id of its publication.
     */
    public record DeckCardRef(String code, String publication) {
    }

    /**
     * The view of a deck for the caller (ADR-032).
     *
     * @param deck              the deck.
     * @param cards             the cards of the owned publications; empty for a teaser.
     * @param ownedProducts     the owned publications of the deck.
     * @param missingProducts   the publications of the deck that the caller does not own.
     */
    public record DeckView(DeckSummary deck, List<DeckCardRef> cards, List<String> ownedProducts,
                           List<String> missingProducts) {
    }

    /**
     * The download of a deck: a link of the web UI, no bytes. The download needs the same ownership in the browser.
     *
     * @param path     the path of the download below the base URL of the Torg Codex.
     * @param fileName the name of the file.
     * @param format   the format.
     */
    public record DeckDownload(String path, String fileName, String format) {
    }

    /**
     * The system information that the pages show now.
     *
     * @param message the message; {@code null} if none is shown.
     */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record CurrentSystemInformation(Object message) {
    }

    /**
     * The confirmation of a write without a record to return.
     *
     * @param target the id or slug of the target.
     * @param done   what happened, for example {@code deleted}.
     */
    public record Done(String target, String done) {
    }

    /**
     * The number of events sent again.
     *
     * @param sent the number of events.
     */
    public record Sent(int sent) {
    }
}
