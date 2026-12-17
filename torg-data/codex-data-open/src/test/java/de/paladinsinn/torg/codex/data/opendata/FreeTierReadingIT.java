/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.data.opendata.FreeTierUseCases.Queries;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.ReferencesEntries;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Data check of the free tier (ADR-047): an anonymous caller reads the open data through the use cases of
 * {@code codex-application} with the persistence adapters of {@code codex-data}, without HTTP and without the web
 * layer. Every open entry is readable in full, the open data holds no teaser rows (ADR-047), and nothing that an
 * anonymous caller reads points to an entry that is not open. This check proves that the data fits the rule. It does not test
 * the censoring itself, which is tested with synthetic data (ADR-047).
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@Import(FreeTierUseCases.class)
@DisplayName("Free tier reading of the open data")
class FreeTierReadingIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine")
            .withInitScript("codex-schema.sql");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Queries queries;

    static Stream<OpenArea> areas() {
        return OpenArea.ALL.stream();
    }

    @ParameterizedTest(name = "{0}: the anonymous list holds exactly the fully open entries")
    @MethodSource("areas")
    void theListHoldsExactlyTheFullyOpenEntries(final OpenArea area) {
        Set<UUID> open = ids("SELECT e.id FROM " + area.table() + " e WHERE " + area.fullyOpen());

        List<? extends ProductBoundEntry> listed = query(area).findAll();

        assertThat(listed).as("entries of %s", area.table()).hasSameSizeAs(open)
                .allSatisfy(entry -> assertThat(entry.products()).contains(OpenArea.FREE_TIER));
        assertThat(listed.stream().map(ProductBoundEntry::id)).containsExactlyInAnyOrderElementsOf(open);
        assertThat(query(area).peekAll()).hasSameSizeAs(listed);
    }

    @ParameterizedTest(name = "{0}: every fully open entry is readable in full")
    @MethodSource("areas")
    void everyFullyOpenEntryIsReadableInFull(final OpenArea area) {
        Set<UUID> open = ids("SELECT e.id FROM " + area.table() + " e WHERE " + area.fullyOpen());

        assertThat(open).isNotEmpty();
        for (UUID id : open) {
            assertThat(query(area).findById(id)).as("%s %s", area.table(), id)
                    .isInstanceOfSatisfying(EntryAccess.Granted.class, granted -> {
                        ProductBoundEntry entry = granted.entry();
                        assertThat(entry.id()).isEqualTo(id);
                        assertThat(entry.name()).isNotBlank();
                        assertThat(entry.entityType()).isEqualTo(area.type());
                        assertThat(entry.products()).contains(OpenArea.FREE_TIER);
                    });
        }
    }

    @ParameterizedTest(name = "{0}: the open data holds no teaser row")
    @MethodSource("areas")
    void everyTeaserRowIsReturnedAsATeaserOnly(final OpenArea area) {
        Set<UUID> teasers = ids("SELECT e.id FROM " + area.table() + " e WHERE " + area.teaser());

        // Since 2026-12-17 the open data holds no purchase teasers (ADR-047); the checks below stay for any future row.
        assertThat(teasers).isEmpty();
        for (UUID id : teasers) {
            Set<String> products = new TreeSet<>(jdbc.queryForList("SELECT product FROM " + area.products()
                    + " WHERE " + area.owner() + " = ?", String.class, id));
            assertThat(query(area).findById(id)).as("%s %s", area.table(), id)
                    .isInstanceOfSatisfying(EntryAccess.Teaser.class, teaser -> {
                        assertThat(teaser.id()).isEqualTo(id);
                        assertThat(teaser.type()).isEqualTo(area.type());
                        assertThat(teaser.requiredProducts()).containsExactlyElementsOf(products)
                                .doesNotContain(OpenArea.FREE_TIER);
                    });
        }
        if (!teasers.isEmpty()) {
            assertThat(query(area).findAll().stream().map(ProductBoundEntry::id)).doesNotContainAnyElementsOf(teasers);
        }
    }

    @ParameterizedTest(name = "{0}: no entry lacks products")
    @MethodSource("areas")
    void noEntryLacksProducts(final OpenArea area) {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + area.table() + " e WHERE " + area.withoutProducts(),
                Integer.class)).isZero();
        query(area).findAll();

        assertThat(queries.withoutProducts()).as("entries the use cases reported without products").isEmpty();
    }

    @Test
    @DisplayName("the lists of spells, powers, and miracles reference only entries that an anonymous caller reads")
    void listEntriesPointToFullyOpenEntriesOnly() {
        for (OpenArea listArea : OpenArea.ALL.stream().filter(area -> area.table().endsWith("_list")).toList()) {
            OpenArea memberArea = OpenArea.ALL.stream().filter(area -> area.table()
                    .equals(listArea.table().replace("_list", ""))).findFirst().orElseThrow();
            Set<UUID> readable = new HashSet<>(ids("SELECT e.id FROM " + memberArea.table() + " e WHERE "
                    + memberArea.fullyOpen()));

            List<? extends ProductBoundEntry> lists = query(listArea).findAll();

            assertThat(lists).isNotEmpty().allSatisfy(list -> assertThat(referenced(list)).isSubsetOf(readable));
        }
    }

    @Test
    @DisplayName("publications and tags are open without a product, and no entry tag exists in the open data")
    void publicationsAndTagsAreReadable() {
        assertThat(queries.publications().findAll()).hasSize(count("torg_publication")).isNotEmpty()
                .allSatisfy(publication -> assertThat(publication.name()).isNotBlank());
        assertThat(queries.tags().findAll()).hasSize(count("torg_tag")).isNotEmpty();
        assertThat(count("torg_entry_tag")).isZero();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<UUID> referenced(final ProductBoundEntry list) {
        return ((ReferencesEntries) list).referencedEntries();
    }

    private RestrictedCatalogQuery<? extends ProductBoundEntry> query(final OpenArea area) {
        return queries.catalog().get(area.type());
    }

    private Set<UUID> ids(final String sql) {
        return new HashSet<>(jdbc.queryForList(sql, UUID.class));
    }

    private int count(final String table) {
        Integer result = jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
        return result == null ? 0 : result;
    }
}
