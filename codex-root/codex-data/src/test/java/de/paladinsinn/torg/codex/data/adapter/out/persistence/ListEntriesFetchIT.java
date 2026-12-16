/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.repository.MiracleListRepository;
import de.paladinsinn.torg.codex.data.repository.PowerListRepository;
import de.paladinsinn.torg.codex.data.repository.SpellListRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The ordered entries of spell, power and miracle lists are always mapped to the domain model, so they must
 * be loaded with the list itself. Persistence adapters read outside any transaction, and the application
 * runs without open-session-in-view; a lazily fetched collection would then fail with a
 * {@code LazyInitializationException} once the repository call has returned.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class ListEntriesFetchIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:19-alpine")
            .withCopyFileToContainer(MountableFile.forClasspathResource("codex-schema.sql"),
                    "/docker-entrypoint-initdb.d/codex-schema.sql");

    private final List<UUID> entries = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

    @Autowired
    private SpellListRepository spellLists;

    @Autowired
    private PowerListRepository powerLists;

    @Autowired
    private MiracleListRepository miracleLists;

    @Test
    void spellListEntriesAreReadableAfterTheRepositoryCallReturned() {
        SpellList list = new SpellList();
        list.setName("fetch-test spell list");
        list.setSpells(entries);
        UUID id = spellLists.save(list).getId();

        try {
            assertThat(spellLists.findById(id).orElseThrow().getSpells()).containsExactlyElementsOf(entries);
        } finally {
            spellLists.deleteById(id);
        }
    }

    @Test
    void powerListEntriesAreReadableAfterTheRepositoryCallReturned() {
        PowerList list = new PowerList();
        list.setName("fetch-test power list");
        list.setPowers(entries);
        UUID id = powerLists.save(list).getId();

        try {
            assertThat(powerLists.findById(id).orElseThrow().getPowers()).containsExactlyElementsOf(entries);
        } finally {
            powerLists.deleteById(id);
        }
    }

    @Test
    void miracleListEntriesAreReadableAfterTheRepositoryCallReturned() {
        MiracleList list = new MiracleList();
        list.setName("fetch-test miracle list");
        list.setMiracles(entries);
        UUID id = miracleLists.save(list).getId();

        try {
            assertThat(miracleLists.findById(id).orElseThrow().getMiracles()).containsExactlyElementsOf(entries);
        } finally {
            miracleLists.deleteById(id);
        }
    }
}
