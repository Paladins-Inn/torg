/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.card;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Field;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Footer;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.AttributeField;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Attributes;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Prose;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.ProseMap;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Publication;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Maps catalog detail results to Discord cards (ADR-038).
 *
 * <p>The card follows the descriptor of the {@code CatalogCategoryRegistry}, like the detail page of the web reader.
 * The <em>front side</em> holds the header and all attribute groups; the <em>full card</em> adds prose sections and
 * embedded references. All markup passes the {@link Censor} of the current user, so this mapper must run inside the
 * security scope of the requester.</p>
 */
public final class DiscordCardMapper {

    /** Discord limits for embeds and messages. */
    static final int MAX_TITLE = 256;
    static final int MAX_DESCRIPTION = 4096;
    /** Room the list embed keeps free below {@link #MAX_DESCRIPTION} for the closing "… and n more" line. */
    private static final int LIST_TAIL_RESERVE = 64;
    static final int MAX_FIELDS = 25;
    static final int MAX_FIELD_NAME = 256;
    static final int MAX_FIELD_VALUE = 1024;
    static final int MAX_FOOTER = 2048;
    static final int MAX_EMBEDS = 10;
    static final int MAX_MESSAGE_CHARACTERS = 6000;

    private static final int INLINE_FIELD_LENGTH = 40;
    private static final String ELLIPSIS = "…";
    private static final int[] AREA_COLORS = {
            0x8E44AD, 0x2980B9, 0x27AE60, 0xD35400, 0xC0392B, 0x16A085, 0xF39C12, 0x2C3E50, 0x7F8C8D};

    private final CurrentUserCensorFactory censorFactory;
    private final DiscordMarkdownConverter markdown;

    /**
     * @param censorFactory censor of the current security context
     * @param markdown      HTML to Discord Markdown converter
     */
    public DiscordCardMapper(final CurrentUserCensorFactory censorFactory, final DiscordMarkdownConverter markdown) {
        this.censorFactory = censorFactory;
        this.markdown = markdown;
    }

    /**
     * Maps a detail lookup result to a card.
     *
     * @param result result of {@code CatalogBrowseQuery#findDetail}
     * @return the card
     */
    public DiscordCard toCard(final CatalogDetailResult result) {
        return switch (result) {
            case CatalogDetailResult.GrantedProductEntry granted -> entryCard(granted.descriptor(), granted.entry(),
                    granted.canonicalSlug(), granted.cosmLabels(), granted.embeddedReferences(),
                    sourceNames(granted.entry().productCodexIds(), granted.publications()));
            case CatalogDetailResult.PublicReferenceEntry reference -> entryCard(reference.descriptor(),
                    reference.entry(), reference.canonicalSlug(), reference.cosmLabels(),
                    reference.embeddedReferences(), List.of());
            case CatalogDetailResult.RestrictedTeaser teaser ->
                    teaserCard(teaser.area(), teaser.teaser().name(), teaser.requiredProducts());
            case CatalogDetailResult.ReferenceTeaser teaser ->
                    teaserCard(teaser.area(), teaser.name(), teaser.requiredProducts());
            case CatalogDetailResult.Absent absent -> DiscordCard.single(DiscordCard.Kind.ABSENT, new Embed(
                    "Not found", null, "There is no such entry in " + absent.area().displayName() + ".",
                    color(absent.area()), null, null));
        };
    }

    /**
     * Renders a list of readable entries of an area.
     *
     * @param area    catalog area
     * @param entries entries the requester may read
     * @return the list embed
     */
    public Embed toList(final CatalogArea area, final List<ResolvedEntry> entries) {
        return listEmbed(area.displayName(), area.canonicalPath(), area, area, entries);
    }

    /**
     * Renders the readable members of one list or group of a list area, for example the spells of a spell list.
     *
     * @param listArea   list area, for example spell lists
     * @param listName   name of the list
     * @param listSlug   canonical slug of the list, for the link to its detail page
     * @param memberArea area of the members, for example spells
     * @param entries    members the requester may read
     * @return the list embed, titled for example {@code Spell List: Cantrips (12)}
     */
    public Embed toMemberList(final CatalogArea listArea, final String listName, final String listSlug,
                              final CatalogArea memberArea, final List<ResolvedEntry> entries) {
        return listEmbed(listArea.singularName() + ": " + listName, listArea.detailPath(listSlug), listArea, memberArea,
                entries);
    }

    /**
     * Renders the answer for a list that does not exist or that the requester may not read.
     *
     * @param listArea list area
     * @return the embed
     */
    public Embed toUnknownList(final CatalogArea listArea) {
        return new Embed("Unknown list.", null, "There is no such list in " + listArea.displayName() + ".",
                color(listArea), null, null);
    }

    private Embed listEmbed(final String heading, final String path, final CatalogArea area,
                            final CatalogArea entryArea, final List<ResolvedEntry> entries) {
        StringBuilder description = new StringBuilder();
        int shown = 0;
        for (ResolvedEntry resolved : entries) {
            String line = "• " + link(resolved.entry().name(), entryArea.detailPath(resolved.canonicalSlug())) + "\n";
            if (description.length() + line.length() > MAX_DESCRIPTION - LIST_TAIL_RESERVE) {
                break;
            }
            description.append(line);
            shown++;
        }
        if (entries.isEmpty()) {
            description.append("No entries.");
        } else if (shown < entries.size()) {
            description.append("… and ").append(entries.size() - shown).append(" more in the web reader.");
        }
        return new Embed(truncate(heading + " (" + entries.size() + ")", MAX_TITLE),
                markdown.absolute(path), description.toString().strip(), color(area), null, null);
    }

    @SuppressWarnings("unchecked")
    private DiscordCard entryCard(
            final CatalogCategoryDescriptor<? extends CatalogEntry> rawDescriptor,
            final CatalogEntry entry,
            final String canonicalSlug,
            final Map<String, String> cosmLabels,
            final Map<String, List<LinkedEntryRef>> embeddedReferences,
            final List<String> sources) {
        CatalogCategoryDescriptor<CatalogEntry> descriptor = (CatalogCategoryDescriptor<CatalogEntry>) rawDescriptor;
        CatalogArea area = descriptor.area();
        Censor censor = censorFactory.create();
        String url = markdown.absolute(area.detailPath(canonicalSlug));
        Footer footer = sources.isEmpty() ? null : new Footer(truncate("Source: " + String.join(", ", sources), MAX_FOOTER));

        List<Field> attributeFields = new ArrayList<>();
        List<Embed> proseEmbeds = new ArrayList<>();
        for (DetailSectionDescriptor<CatalogEntry> section : descriptor.detailSections()) {
            switch (section) {
                case Attributes<CatalogEntry> attributes -> attributeFields.addAll(attributeFields(attributes, entry, censor));
                case Prose<CatalogEntry> prose -> proseEmbed(prose.title(), prose.rawMarkupExtractor().apply(entry), censor, area)
                        .ifPresent(proseEmbeds::add);
                case ProseMap<CatalogEntry> proseMap -> {
                    Map<String, String> items = proseMap.rawMarkupMapExtractor().apply(entry);
                    if (items != null) {
                        items.forEach((key, raw) -> proseEmbed(proseMap.title() + ": " + key, raw, censor, area)
                                .ifPresent(proseEmbeds::add));
                    }
                }
                default -> {
                    // Embedded references are rendered from the resolved references; galleries are web-only.
                }
            }
        }

        List<Embed> front = new ArrayList<>();
        List<List<Field>> fieldChunks = chunk(attributeFields);
        for (int index = 0; index < fieldChunks.size(); index++) {
            boolean first = index == 0;
            front.add(new Embed(first ? truncate(entry.name(), MAX_TITLE) : null, first ? url : null,
                    first ? headerLine(area, entry, cosmLabels) : null, color(area), fieldChunks.get(index),
                    index == fieldChunks.size() - 1 ? footer : null));
        }

        List<Embed> full = new ArrayList<>(front);
        full.addAll(proseEmbeds);
        referencesEmbed(embeddedReferences, area).ifPresent(full::add);
        return new DiscordCard(DiscordCard.Kind.ENTRY, withinMessageLimits(front, url), withinMessageLimits(full, url));
    }

    private List<Field> attributeFields(final Attributes<CatalogEntry> attributes, final CatalogEntry entry,
                                        final Censor censor) {
        List<Field> fields = new ArrayList<>();
        for (AttributeField<CatalogEntry> field : attributes.fields()) {
            String raw = field.valueExtractor().apply(entry);
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String value = field.renderAsMarkup() ? markdown.convert(censor.apply(raw)) : raw.strip();
            if (!value.isEmpty()) {
                fields.add(new Field(truncate(field.label(), MAX_FIELD_NAME), truncate(value, MAX_FIELD_VALUE),
                        value.length() <= INLINE_FIELD_LENGTH));
            }
        }
        return fields;
    }

    private Optional<Embed> proseEmbed(final String title, final String raw, final Censor censor,
                                       final CatalogArea area) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String text = markdown.convert(censor.apply(raw));
        if (text.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Embed(truncate(title, MAX_TITLE), null, truncate(text, MAX_DESCRIPTION),
                color(area), null, null));
    }

    private Optional<Embed> referencesEmbed(final Map<String, List<LinkedEntryRef>> references,
                                            final CatalogArea area) {
        List<Field> fields = new ArrayList<>();
        references.forEach((title, refs) -> {
            if (!refs.isEmpty() && fields.size() < MAX_FIELDS) {
                String value = refs.stream().map(ref -> link(ref.name(), ref.detailPath()))
                        .collect(Collectors.joining(", "));
                fields.add(new Field(truncate(title, MAX_FIELD_NAME), truncate(value, MAX_FIELD_VALUE), false));
            }
        });
        if (fields.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Embed("References", null, null, color(area), fields, null));
    }

    private DiscordCard teaserCard(final CatalogArea area, final String name,
                                   final List<RequiredProductRef> requiredProducts) {
        StringBuilder description = new StringBuilder("This entry is part of a publication you have not registered:");
        for (RequiredProductRef product : requiredProducts) {
            description.append("\n• ").append(product.publication()
                    .map(publication -> publication.productUrl() == null
                            ? link(publication.name(), publication.catalogArea().detailPath(publication.slug()))
                            : "[" + publication.name() + "](" + publication.productUrl() + ")")
                    .orElse(product.codexId()));
        }
        return DiscordCard.single(DiscordCard.Kind.TEASER, new Embed(truncate(name, MAX_TITLE), null,
                truncate(description.toString(), MAX_DESCRIPTION), color(area), null, null));
    }

    private String headerLine(final CatalogArea area, final CatalogEntry entry, final Map<String, String> cosmLabels) {
        StringBuilder header = new StringBuilder("*").append(area.singularName()).append('*');
        Set<String> cosms = entry.cosmSlugs();
        if (!cosms.isEmpty()) {
            header.append(" · ").append(cosms.stream().sorted()
                    .map(slug -> cosmLabels.getOrDefault(slug, slug))
                    .collect(Collectors.joining(", ")));
        }
        entry.clearance().map(ClearanceLevel::getFullName).map(EntityType::toDisplayName)
                .ifPresent(clearance -> header.append(" · Clearance ").append(clearance));
        return header.toString();
    }

    private String link(final String name, final String path) {
        String url = markdown.absolute(path);
        return url == null ? name : "[" + name + "](" + url + ")";
    }

    private static List<String> sourceNames(final Set<String> codexIds, final List<Publication> publications) {
        Map<String, String> names = new LinkedHashMap<>();
        for (Publication publication : publications) {
            names.put(publication.codexId(), publication.name());
        }
        return codexIds.stream().sorted().map(id -> names.getOrDefault(id, id)).toList();
    }

    private static List<List<Field>> chunk(final List<Field> fields) {
        List<List<Field>> chunks = new ArrayList<>();
        for (int start = 0; start < fields.size(); start += MAX_FIELDS) {
            chunks.add(List.copyOf(fields.subList(start, Math.min(fields.size(), start + MAX_FIELDS))));
        }
        if (chunks.isEmpty()) {
            chunks.add(List.of());
        }
        return chunks;
    }

    /**
     * Keeps a message within Discord's limits of 10 embeds and 6000 characters. Embeds that do not fit are dropped
     * and replaced by a pointer to the web reader.
     */
    static List<Embed> withinMessageLimits(final List<Embed> embeds, final String url) {
        String pointer = url == null ? "Read the full entry in the web reader." : "Read the full entry: " + url;
        Embed note = new Embed(null, null, pointer, null, null, null);
        List<Embed> kept = new ArrayList<>();
        int characters = 0;
        for (int index = 0; index < embeds.size(); index++) {
            Embed embed = embeds.get(index);
            boolean last = index == embeds.size() - 1;
            int reserve = last ? 0 : note.characterCount();
            int slotsLeft = MAX_EMBEDS - kept.size() - (last ? 0 : 1);
            if (slotsLeft <= 0 || characters + embed.characterCount() + reserve > MAX_MESSAGE_CHARACTERS) {
                if (kept.isEmpty()) {
                    kept.add(shrink(embed, MAX_MESSAGE_CHARACTERS - note.characterCount()));
                }
                kept.add(note);
                return List.copyOf(kept);
            }
            kept.add(embed);
            characters += embed.characterCount();
        }
        return List.copyOf(kept);
    }

    /** Drops trailing fields and shortens the description until the embed fits into {@code budget} characters. */
    private static Embed shrink(final Embed embed, final int budget) {
        List<Field> fields = embed.fields() == null ? new ArrayList<>() : new ArrayList<>(embed.fields());
        Embed current = embed;
        while (current.characterCount() > budget && !fields.isEmpty()) {
            fields.removeLast();
            current = new Embed(embed.title(), embed.url(), embed.description(), embed.color(), fields, embed.footer());
        }
        int overflow = current.characterCount() - budget;
        if (overflow > 0) {
            String description = current.description();
            current = new Embed(current.title(), current.url(),
                    truncate(description, Math.max(ELLIPSIS.length(), description.length() - overflow)),
                    current.color(), current.fields(), current.footer());
        }
        return current;
    }

    static String truncate(final String text, final int max) {
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max - ELLIPSIS.length()) + ELLIPSIS;
    }

    private static Integer color(final CatalogArea area) {
        return AREA_COLORS[area.ordinal() % AREA_COLORS.length];
    }
}
