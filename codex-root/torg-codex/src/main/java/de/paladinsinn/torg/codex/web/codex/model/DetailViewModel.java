/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generic view model for rendering the complete detailed view of any accessible catalog entry
 * across all 18 categories (FR-007, FR-016).
 *
 * @param nav             shared global navigation model
 * @param area            catalog area
 * @param header          entry title, canonical URL, clearance, and cosm badges
 * @param attributeGroups structured statistics and attribute cards
 * @param proseSections   censored and sanitized rich-text prose blocks
 * @param embeddedGroups  titled lists of accessible referenced entries
 * @param publications    source publication attribution links
 * @param contentTiles     positive-count content tiles on publication detail pages
 * @param thumbnail        optional publication thumbnail URLs (publication details only)
 * @param gallerySections  image gallery sections (e.g. a card deck's owned cards)
 * @param deckGroups       deck-type groups of a publication's deck contributions (ADR-032)
 * @param tags             tag badges of the entry (ADR-035)
 * @param members          member table of a list detail page ({@code null} for other entries)
 * @param editUrl          the address of the editorial page for the button "Edit"; {@code null} for a
 *                         caller without an editorial role and for a card deck (ADR-025)
 */
public record DetailViewModel(
        NavContextViewModel nav,
        CatalogArea area,
        DetailHeader header,
        List<AttributeGroupViewModel> attributeGroups,
        List<RenderedProseSection> proseSections,
        Map<String, List<LinkedEntryViewModel>> embeddedGroups,
        List<PublicationLinkViewModel> publications,
        List<PublicationContentTile> contentTiles,
        PublicationThumbnailViewModel thumbnail,
        List<GallerySectionViewModel> gallerySections,
        List<PublicationDeckGroupViewModel> deckGroups,
        List<TagBadgeViewModel> tags,
        TableViewModel members,
        String editUrl) {

    public DetailViewModel {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }

    /** Creates the page of an entry without a member table. */
    @SuppressWarnings("java:S107") // mirrors the record components
    public DetailViewModel(
            final NavContextViewModel nav,
            final CatalogArea area,
            final DetailHeader header,
            final List<AttributeGroupViewModel> attributeGroups,
            final List<RenderedProseSection> proseSections,
            final Map<String, List<LinkedEntryViewModel>> embeddedGroups,
            final List<PublicationLinkViewModel> publications,
            final List<PublicationContentTile> contentTiles,
            final PublicationThumbnailViewModel thumbnail,
            final List<GallerySectionViewModel> gallerySections,
            final List<PublicationDeckGroupViewModel> deckGroups,
            final List<TagBadgeViewModel> tags) {
        this(nav, area, header, attributeGroups, proseSections, embeddedGroups, publications, contentTiles, thumbnail,
                gallerySections, deckGroups, tags, null, null);
    }

    public DetailViewModel(
            final NavContextViewModel nav,
            final CatalogArea area,
            final DetailHeader header,
            final List<AttributeGroupViewModel> attributeGroups,
            final List<RenderedProseSection> proseSections,
            final Map<String, List<LinkedEntryViewModel>> embeddedGroups,
            final List<PublicationLinkViewModel> publications) {
        this(nav, area, header, attributeGroups, proseSections, embeddedGroups, publications,
                List.of(), null, List.of(), List.of(), List.of(), null);
    }

    /** Creates the page of a list entry with its member table and without an edit button. */
    @SuppressWarnings("java:S107") // mirrors the record components
    public DetailViewModel(
            final NavContextViewModel nav,
            final CatalogArea area,
            final DetailHeader header,
            final List<AttributeGroupViewModel> attributeGroups,
            final List<RenderedProseSection> proseSections,
            final Map<String, List<LinkedEntryViewModel>> embeddedGroups,
            final List<PublicationLinkViewModel> publications,
            final List<PublicationContentTile> contentTiles,
            final PublicationThumbnailViewModel thumbnail,
            final List<GallerySectionViewModel> gallerySections,
            final List<PublicationDeckGroupViewModel> deckGroups,
            final List<TagBadgeViewModel> tags,
            final TableViewModel members) {
        this(nav, area, header, attributeGroups, proseSections, embeddedGroups, publications, contentTiles, thumbnail,
                gallerySections, deckGroups, tags, members, null);
    }

    /**
     * This page with the button <strong>Edit</strong> of an editorial role (ADR-025).
     *
     * @param url the address of the editorial page of the entry; {@code null} for no button
     * @return the page with the button
     */
    public DetailViewModel withEditUrl(final String url) {
        return new DetailViewModel(nav, area, header, attributeGroups, proseSections, embeddedGroups,
                publications, contentTiles, thumbnail, gallerySections, deckGroups, tags, members, url);
    }

    public DetailViewModel withContentTiles(final List<PublicationContentTile> tiles) {
        return new DetailViewModel(nav, area, header, attributeGroups, proseSections, embeddedGroups,
                publications, tiles, thumbnail, gallerySections, deckGroups, tags, members, editUrl);
    }

    public DetailViewModel withThumbnail(final PublicationThumbnailViewModel pubThumbnail) {
        return new DetailViewModel(nav, area, header, attributeGroups, proseSections, embeddedGroups,
                publications, contentTiles, pubThumbnail, gallerySections, deckGroups, tags, members, editUrl);
    }

    public DetailViewModel withGallerySections(final List<GallerySectionViewModel> sections) {
        return new DetailViewModel(nav, area, header, attributeGroups, proseSections, embeddedGroups,
                publications, contentTiles, thumbnail, sections == null ? List.of() : sections, deckGroups, tags,
                members, editUrl);
    }

    public DetailViewModel withDeckGroups(final List<PublicationDeckGroupViewModel> groups) {
        return new DetailViewModel(nav, area, header, attributeGroups, proseSections, embeddedGroups,
                publications, contentTiles, thumbnail, gallerySections, groups == null ? List.of() : groups, tags,
                members, editUrl);
    }

    /** This page with the entry's tag badges (ADR-035). */
    public DetailViewModel withTags(final List<TagBadgeViewModel> badges) {
        return new DetailViewModel(nav, area, header, attributeGroups, proseSections, embeddedGroups,
                publications, contentTiles, thumbnail, gallerySections, deckGroups, badges, members, editUrl);
    }

    /**
     * This list detail page with the table of its members. The former link list of the members is removed, so the
     * members appear only in the table.
     *
     * @param table the member table
     * @return the page with the member table
     */
    public DetailViewModel withMembers(final TableViewModel table) {
        Map<String, List<LinkedEntryViewModel>> others = new LinkedHashMap<>();
        embeddedGroups.forEach((title, links) -> {
            if (links.stream().noneMatch(link -> link.targetArea() == table.area())) {
                others.put(title, links);
            }
        });
        return new DetailViewModel(nav, area, header, attributeGroups, proseSections, Map.copyOf(others),
                publications, contentTiles, thumbnail, gallerySections, deckGroups, tags, table, editUrl);
    }

    public String thumbnailUrl() {
        return thumbnail != null ? thumbnail.url() : null;
    }

    public String thumbnailFallbackUrl() {
        return thumbnail != null ? thumbnail.fallbackUrl() : null;
    }

    /**
     * Header metadata of a detail page.
     *
     * @param name            entry display name
     * @param canonicalPath   canonical slug-based detail URL
     * @param clearanceSymbol Greek clearance symbol (nullable)
     * @param clearanceName   clearance full name (nullable)
     * @param cosms           cosm badges
     */
    public record DetailHeader(
            String name,
            String canonicalPath,
            String clearanceSymbol,
            String clearanceName,
            List<CosmBadgeViewModel> cosms) {
    }

    /**
     * Positive-count content tile on a publication detail page.
     *
     * @param area      product-bound catalog area
     * @param count     positive distinct accessible entry count
     * @param href      filtered category destination URL (nullable when signed out)
     * @param ariaLabel accessible link label (nullable when signed out)
     */
    public record PublicationContentTile(
            CatalogArea area,
            int count,
            String href,
            String ariaLabel) {
    }
}
