/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.data.model.Tag;
import de.paladinsinn.torg.codex.data.repository.TagRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reads and replaces the tag assignments of catalog entries against the real schema. The entries are random
 * UUIDs, because the assignment table has no foreign key to the entry tables.
 */
class JpaEntryTagAdapterIT extends CodexDataPersistenceTestSupport {

    @Autowired
    private JpaEntryTagAdapter adapter;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private TransactionTemplate transactions;

    private UUID newTag() {
        Tag tag = new Tag();
        tag.setName("tag-" + UUID.randomUUID());
        return tagRepository.saveAndFlush(tag).getId();
    }

    @Test
    void noEntriesYieldNoTags() {
        assertThat(adapter.tagsOf(CatalogArea.RACE, List.of())).isEmpty();
    }

    @Test
    void replacementStoresTheCompleteAssignmentPerAreaAndEntry() {
        UUID entry = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        UUID first = newTag();
        UUID second = newTag();
        UUID third = newTag();

        transactions.executeWithoutResult(status -> {
            adapter.replace(CatalogArea.RACE, entry, Set.of(first, second));
            adapter.replace(CatalogArea.RACE, other, Set.of(third));
        });

        assertThat(adapter.tagsOf(CatalogArea.RACE, List.of(entry, other, UUID.randomUUID())))
                .containsOnlyKeys(entry, other)
                .containsEntry(entry, Set.of(first, second)).containsEntry(other, Set.of(third));
        assertThat(adapter.tagsOf(CatalogArea.PERK, List.of(entry))).isEmpty();

        transactions.executeWithoutResult(status -> adapter.replace(CatalogArea.RACE, entry, Set.of(third)));

        assertThat(adapter.tagsOf(CatalogArea.RACE, List.of(entry))).containsOnlyKeys(entry)
                .containsEntry(entry, Set.of(third));

        transactions.executeWithoutResult(status -> adapter.replace(CatalogArea.RACE, entry, Set.of()));

        assertThat(adapter.tagsOf(CatalogArea.RACE, List.of(entry))).isEmpty();
    }
}
