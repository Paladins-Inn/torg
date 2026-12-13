/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialSummary;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.publication;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.query;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.restricted;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spell;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Editorial read access through the composed sources: product-bound areas delegate to the restricted query's
 * editorial capability, public reference areas are filtered with the editorial read grants (ADR-025).
 */
class EditorialSourcesTest {

    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());
    private static final EditorialScope.Grants AYSLE = new EditorialScope.Grants(false, Set.of("sourcebook-aysle"));

    private final Publication aysle = publication("sourcebook-aysle", "Aysle");
    private final Publication tharkold = publication("sourcebook-tharkold", "Tharkold");
    private final Publication alpha = publication("sourcebook-alpha", "Aysle Atlas");
    private final Article rules = new Article(id("article:rules"), "Rules", null, "Text", null);
    private final Tag magic = new Tag(id("tag:magic"), "Magic", null, null, null);
    private final Spell fireball = spell("Fireball", Set.of("sourcebook-aysle"), null);
    private final Spell lightning = spell("Lightning", Set.of("sourcebook-tharkold"), null);

    private final List<EditorialPermissionsPort.Operation> operations = new ArrayList<>();
    private EditorialScope.Grants grants = CHIEF;
    private final EditorialPermissionsPort permissions = operation -> {
        operations.add(operation);
        return grants;
    };

    private final EditorialSources sources = EditorialSources.builder(query(List.of(tharkold, aysle, alpha)), permissions)
            .restricted(CatalogArea.SPELL, restricted(EntityType.SPELL, List.of(fireball, lightning), permissions))
            .articles(query(List.of(rules)))
            .tags(query(List.of(magic)))
            .build();

    @Test
    void onlyComposedAreasHaveASource() {
        assertThat(sources.source(CatalogArea.PUBLICATION)).isPresent();
        assertThat(sources.source(CatalogArea.SPELL)).isPresent();
        assertThat(sources.source(CatalogArea.ARTICLE)).isPresent();
        assertThat(sources.source(CatalogArea.TAG)).isPresent();
        assertThat(sources.source(CatalogArea.RACE)).isEmpty();
    }

    @Test
    void allPublicationsAreListedWithoutEditorialFiltering() {
        grants = EditorialScope.Grants.NONE;

        assertThat(sources.publications()).containsExactly(tharkold, aysle, alpha);
        assertThat(operations).isEmpty();
    }

    @Test
    void publicationSearchIsFilteredByReadGrantsNameAndPage() {
        var publications = sources.source(CatalogArea.PUBLICATION).orElseThrow();

        var first = publications.search(null, 0, 2);
        assertThat(first.items()).extracting(EditorialSummary::name).containsExactly("Aysle", "Aysle Atlas");
        assertThat(first.nextOffset()).isEqualTo(2);
        var last = publications.search(null, 2, 2);
        assertThat(last.items()).extracting(EditorialSummary::name).containsExactly("Tharkold");
        assertThat(last.nextOffset()).isNull();
        assertThat(publications.search("  ATLAS ", 0, 10).items()).extracting(EditorialSummary::id)
                .containsExactly(alpha.id());

        grants = AYSLE;
        assertThat(publications.search("", 0, 10).items()).extracting(EditorialSummary::id).containsExactly(aysle.id());
        assertThat(operations).containsOnly(EditorialPermissionsPort.Operation.READ);
    }

    @Test
    void publicationDetailsAreAuthorizedAndMissingOrHiddenOnesAreIndistinguishable() {
        var publications = sources.source(CatalogArea.PUBLICATION).orElseThrow();
        grants = AYSLE;

        assertThat(publications.detail(aysle.id())).contains(aysle);
        assertThat(publications.detail(tharkold.id())).isEmpty();
        assertThat(publications.detail(id("missing"))).isEmpty();
    }

    @Test
    void articlesAndTagsAreVisibleToEditorsInChiefOnly() {
        var articles = sources.source(CatalogArea.ARTICLE).orElseThrow();
        var tags = sources.source(CatalogArea.TAG).orElseThrow();

        assertThat(articles.search("", 0, 10).items()).extracting(EditorialSummary::id).containsExactly(rules.id());
        assertThat(tags.detail(magic.id())).contains(magic);

        grants = AYSLE;
        assertThat(articles.search("", 0, 10).items()).isEmpty();
        assertThat(articles.detail(rules.id())).isEmpty();
        assertThat(tags.search("", 0, 10).items()).isEmpty();
    }

    @Test
    void productBoundAreasUseTheEditorialCapabilityOfTheRestrictedQuery() {
        var spells = sources.source(CatalogArea.SPELL).orElseThrow();
        grants = AYSLE;

        assertThat(spells.search("", 0, 10).items()).extracting(EditorialSummary::id).containsExactly(fireball.id());
        assertThat(spells.detail(fireball.id())).contains(fireball);
        assertThat(spells.detail(lightning.id())).isEmpty();
    }
}
