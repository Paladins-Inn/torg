/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.AreaSource;
import de.paladinsinn.torg.codex.application.service.RestrictedCatalogQueryService;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.CatalogPageRequest;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Reference test of the spec "Pagination-Safe Catalog Table Tests": censoring decides how many entries count towards
 * the paging threshold, so the same item table pages for an owner but not for the anonymous reader. The test composes
 * the real censoring ({@link RestrictedCatalogQueryService} with {@link CatalogAccessPolicy}), the real
 * {@link CatalogBrowseService}, and the real paging of {@link CodexViewMapper} with stub ports. It generates its items
 * in code and checks counts only, so changes of the catalog data cannot change its result (ADR-047).
 */
class CatalogPaginationCensoringTest {

    private static final String CORE = "core-rulebook";
    private static final String AYSLE = "sourcebook-aysle";
    private static final String THIRD = "drm-third-product";

    private static final Set<String> ANONYMOUS = Set.of(CORE);
    private static final Set<String> OWNER = Set.of(CORE, AYSLE);

    private final List<Item> items = generateCatalog();

    @Test
    void theAnonymousReaderSeesAllFreeItemsOnOneTableWithoutPagination() {
        // The default page size is 100: a list of more than 100 entries has pages, so "all" shows one table.
        TableViewModel table = table(ANONYMOUS, new CatalogPageRequest(1, CatalogPageRequest.ALL, true));

        assertThat(table.pagination().totalPages()).isEqualTo(1);
        assertThat(table.rows()).hasSize(245);
        assertThat(table.totalAccessibleCount()).isEqualTo(245);
    }

    @Test
    void theOwnerTablePagesAndAllPagesHoldExactlyTheAccessibleItems() {
        int rows = 0;
        for (int page = 1; page <= 6; page++) {
            TableViewModel table = table(OWNER, new CatalogPageRequest(page, "50", true));

            assertThat(table.pagination()).as("page %d", page).isNotNull();
            assertThat(table.pagination().total()).isEqualTo(265);
            assertThat(table.pagination().totalPages()).isEqualTo(6);
            assertThat(table.rows()).as("rows of page %d", page).hasSize(page < 6 ? 50 : 15);
            rows += table.rows().size();
        }

        assertThat(rows).as("a gated item on any page raises the sum, a lost item lowers it").isEqualTo(265);
    }

    private TableViewModel table(final Set<String> owned, final CatalogPageRequest pageRequest) {
        CatalogPersistencePort<Item> persistence = new StubPersistence(items);
        RestrictedCatalogQueryService<Item> restricted = new RestrictedCatalogQueryService<>(EntityType.ITEM,
                persistence, () -> OwnedProducts.of(owned), (area, id, name) -> { }, new CatalogAccessPolicy());
        CatalogBrowseService browse = new CatalogBrowseService(
                List.of(AreaSource.restricted(CatalogArea.ITEM, restricted)), CatalogUsageObserver.NO_OP);

        CurrentUserCensorFactory censorFactory = mock(CurrentUserCensorFactory.class);
        when(censorFactory.create()).thenReturn(Censor.of(markupService(), owned));
        return new CodexViewMapper(censorFactory).toTableViewModel(
                browse.browse(CatalogArea.ITEM, CatalogFilterCriteria.empty()), null, pageRequest);
    }

    private static List<Item> generateCatalog() {
        List<Item> generated = new ArrayList<>();
        generated.addAll(generate("free", 245, CORE));
        generated.addAll(generate("aysle", 20, AYSLE, THIRD));
        generated.addAll(generate("third", 5, THIRD));
        generated.addAll(generate("unassigned", 5));
        return generated;
    }

    private static List<Item> generate(final String kind, final int count, final String... products) {
        List<Item> generated = new ArrayList<>();
        for (int n = 1; n <= count; n++) {
            generated.add(new Item(UUID.randomUUID(), "GEN-%s-%03d".formatted(kind, n), null, Set.of(products),
                    "GENERAL_GEAR", Set.of(), null, null, null, null, null, null, null, null, null,
                    "Generated item.", null));
        }
        return generated;
    }

    private static TorgMarkupService markupService() {
        var conditionalProcessor = new ConditionalBlockProcessor();
        var entityProcessor = new EntityReferenceProcessor();
        var rawHtmlProcessor = new RawHtmlProcessor();
        var gameTokenProcessor = new GameTokenProcessor();
        var markdownProcessor = new MarkdownProcessor();
        return new TorgMarkupService(conditionalProcessor, entityProcessor, rawHtmlProcessor,
                new EntityBlockProcessor((area, slug) -> Optional.empty(), conditionalProcessor,
                        entityProcessor, rawHtmlProcessor, gameTokenProcessor, markdownProcessor),
                gameTokenProcessor, markdownProcessor);
    }

    /** Stub driven port that returns the generated items. */
    private record StubPersistence(List<Item> items) implements CatalogPersistencePort<Item> {

        @Override
        public List<Item> findAll() {
            return items;
        }

        @Override
        public Optional<Item> findById(final UUID id) {
            return items.stream().filter(item -> item.id().equals(id)).findFirst();
        }

        @Override
        public List<Item> findByCosm(final String cosm) {
            return List.of();
        }
    }
}
