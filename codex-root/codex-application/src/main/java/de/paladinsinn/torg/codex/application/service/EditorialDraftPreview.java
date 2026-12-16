/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview;
import de.paladinsinn.torg.codex.domain.access.AccessDecision;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Renders an authorized draft for a simulated reader with the same entry gating, purchase teaser and sanitized markup
 * pipeline as the reader (ADR-010, ADR-019, ADR-026). The simulated reader owns the free tier plus the selected
 * publications, each of which must be assigned to the draft or named by one of its conditions and lie within the
 * editor's grants; any other selection is denied. The simulated ownership is request-local: it is never an identity,
 * an authority or stored, and it is applied only to this draft, never to read further records.
 */
@RequiredArgsConstructor
public final class EditorialDraftPreview implements EditorialPreview {
    private final EditorialCatalogService catalog;
    private final TorgMarkupService markup;
    /** Reader visibility per access decision; UNASSIGNED drafts are rejected as invalid before rendering. */
    private static final Map<AccessDecision, Visibility> VISIBILITY = new EnumMap<>(Map.of(
            AccessDecision.GRANTED, Visibility.READABLE,
            AccessDecision.TEASER, Visibility.TEASER,
            AccessDecision.UNASSIGNED, Visibility.HIDDEN));

    private final CatalogAccessPolicy policy = new CatalogAccessPolicy();
    private final ConditionalBlockProcessor conditions = new ConditionalBlockProcessor();

    @Override
    public Rendering preview(String area, UUID record, EditorialCatalog.Change change, Set<String> owned) {
        var simulation = catalog.simulation(area, record, change);
        Set<String> switchable = simulation.publications().stream().map(Publication::codexId)
                .collect(Collectors.toUnmodifiableSet());
        Set<String> selected = owned == null ? Set.of() : Set.copyOf(owned);
        if (!switchable.containsAll(selected)) {
            throw EditorialCatalogException.denied("Only publications this draft uses and that you may edit can be"
                    + " simulated. Preview again to start from the free tier.");
        }
        OwnedProducts simulated = OwnedProducts.of(selected);
        List<String> products = simulated.codexIds().stream().sorted().toList();
        List<Ownership> ownerships = simulation.publications().stream().map(publication -> new Ownership(
                publication.codexId(), publication.name(), selected.contains(publication.codexId()))).toList();
        CatalogEntry draft = simulation.draft();
        if (!(draft instanceof ProductBoundEntry bound)) {
            return new Rendering(Visibility.READABLE, products, ownerships, sections(draft, simulated.codexIds()));
        }
        Visibility visibility = VISIBILITY.get(policy.decide(bound, simulated));
        return new Rendering(visibility, products, ownerships,
                visibility == Visibility.READABLE ? sections(draft, simulated.codexIds()) : List.of());
    }

    private List<Section> sections(CatalogEntry draft, Set<String> owned) {
        List<Section> sections = new ArrayList<>();
        for (var value : EditorialFields.previewValues(draft)) {
            if (value.getKey().kind() == EditorialCatalog.Kind.MARKDOWN) {
                String html = markup.render(value.getValue(), owned);
                if (!html.isBlank()) {
                    sections.add(new Section(value.getKey().label(), html, null));
                }
            } else {
                String visible = conditions.process(value.getValue(), owned).strip();
                if (!visible.isEmpty()) {
                    sections.add(new Section(value.getKey().label(), null, visible));
                }
            }
        }
        return sections;
    }
}
