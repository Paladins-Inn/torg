/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.markup.spring;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.AttributeField;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Attributes;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Prose;
import de.paladinsinn.torg.codex.domain.markup.BlockContentResolver;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Resolves {@code [BLOCK:area:slug]} tokens by delegating to {@link CatalogBrowseQuery#findDetail},
 * the single existing DRM decision used by the referenced entry's own detail page (ADR-030,
 * constitution Section V). This class makes no separate ownership decision of its own.
 *
 * <p>The area tag is matched against {@link CatalogArea#singularTag()} across all 18 catalog
 * areas (the same vocabulary entity references use for the 14 product-bound areas, plus
 * Publication/Article/Tag, which carry no DRM at all).
 *
 * <p>Field selection mirrors {@code CodexViewMapper}: the catalog area's first {@link Attributes}
 * section if the descriptor declares one, otherwise its primary {@link Prose} section (the one
 * with an empty title, falling back to the first non-blank prose found).
 */
public class CatalogBlockContentResolver implements BlockContentResolver {

    private final CatalogBrowseQuery browseQuery;

    public CatalogBlockContentResolver(final CatalogBrowseQuery browseQuery) {
        this.browseQuery = browseQuery;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<BlockContent> resolve(final String areaTag, final String slug) {
        Optional<CatalogArea> resolvedArea = Arrays.stream(CatalogArea.values())
                .filter(candidate -> candidate.singularTag().equals(areaTag))
                .findFirst();
        if (resolvedArea.isEmpty()) {
            return Optional.empty();
        }
        CatalogArea area = resolvedArea.get();

        CatalogDetailResult result = browseQuery.findDetail(area, slug);
        return switch (result) {
            case CatalogDetailResult.GrantedProductEntry granted -> Optional.of(accessible(
                    (CatalogCategoryDescriptor<CatalogEntry>) granted.descriptor(),
                    granted.entry(),
                    area.detailPath(granted.canonicalSlug())));
            case CatalogDetailResult.PublicReferenceEntry pubRef -> Optional.of(accessible(
                    (CatalogCategoryDescriptor<CatalogEntry>) pubRef.descriptor(),
                    pubRef.entry(),
                    area.detailPath(pubRef.canonicalSlug())));
            case CatalogDetailResult.RestrictedTeaser teaser -> Optional.of(BlockContent.locked(
                    teaser.teaser().name(),
                    area.detailPath(teaser.teaser().id().toString()),
                    requiredProductLabels(teaser.requiredProducts())));
            case CatalogDetailResult.ReferenceTeaser referenceTeaser -> Optional.of(BlockContent.locked(
                    referenceTeaser.name(),
                    area.detailPath(referenceTeaser.id().toString()),
                    requiredProductLabels(referenceTeaser.requiredProducts())));
            case CatalogDetailResult.Absent ignored -> Optional.empty();
        };
    }

    private BlockContent accessible(
            final CatalogCategoryDescriptor<CatalogEntry> descriptor,
            final CatalogEntry entry,
            final String detailPath) {
        for (DetailSectionDescriptor<CatalogEntry> section : descriptor.detailSections()) {
            if (section instanceof Attributes<CatalogEntry> attrs) {
                List<Field> fields = new ArrayList<>();
                for (AttributeField<CatalogEntry> field : attrs.fields()) {
                    String raw = field.valueExtractor().apply(entry);
                    if (raw != null && !raw.isBlank()) {
                        fields.add(new Field(field.label(), raw, field.renderAsMarkup()));
                    }
                }
                if (!fields.isEmpty()) {
                    return BlockContent.withFields(entry.name(), detailPath, fields);
                }
            }
        }

        String primaryProse = null;
        String fallbackProse = null;
        for (DetailSectionDescriptor<CatalogEntry> section : descriptor.detailSections()) {
            if (section instanceof Prose<CatalogEntry> prose) {
                String raw = prose.rawMarkupExtractor().apply(entry);
                if (raw != null && !raw.isBlank()) {
                    if (prose.title() == null || prose.title().isEmpty()) {
                        primaryProse = raw;
                        break;
                    }
                    if (fallbackProse == null) {
                        fallbackProse = raw;
                    }
                }
            }
        }
        String prose = primaryProse != null ? primaryProse : fallbackProse;
        return BlockContent.withProse(entry.name(), detailPath, prose);
    }

    private List<String> requiredProductLabels(final List<RequiredProductRef> requiredProducts) {
        return requiredProducts.stream()
                .map(ref -> ref.publication().map(p -> p.name()).orElse(ref.codexId()))
                .toList();
    }
}
