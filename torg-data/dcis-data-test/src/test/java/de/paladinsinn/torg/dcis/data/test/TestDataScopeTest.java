/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scope check of the synthetic test data (ADR-047, testing concept): fixed counts, invented owners, and no real
 * account names or personal data.
 */
class TestDataScopeTest {
    private static final Path DB = Path.of("src", "main", "resources", "db");
    private static final Path DATA = DB.resolve("load").resolve("dcis-test-operatives.yaml");
    private static final Path FACTIONS = DB.resolve("load").resolve("dcis-test-factions.yaml");
    private static final Set<String> FORBIDDEN = Set.of("klenkes74", "rlichti", "roland", "lichti", "kaiserpfalz");

    @Test
    void holdsExactlyTheExpectedDataFile() throws IOException {
        try (var stream = Files.list(DB.resolve("load"))) {
            assertThat(stream.map(path -> path.getFileName().toString()).toList())
                    .containsExactlyInAnyOrder("dcis-test-factions.yaml", "dcis-test-operatives.yaml");
        }
    }

    @Test
    void holdsFourOperativesAndTwoHistoryEntries() throws IOException {
        String data = Files.readString(DATA);

        assertThat(count(data, "tableName: dcis_operative\\n")).isEqualTo(4);
        assertThat(count(data, "tableName: dcis_operative_history\\n")).isEqualTo(2);
    }

    @Test
    void holdsTheSeedFactionAndOneInventedFaction() throws IOException {
        String data = Files.readString(FACTIONS);
        Matcher matcher = Pattern.compile("name: slug, value: (\\S+)}").matcher(data);
        Set<String> slugs = new TreeSet<>();
        while (matcher.find()) {
            slugs.add(matcher.group(1));
        }

        assertThat(count(data, "tableName: dcis_faction\\n")).isEqualTo(2);
        assertThat(slugs).containsExactly("delphi-council", "other-faction");
    }

    @Test
    void theOperativesBelongToTwoInventedPlayers() throws IOException {
        Matcher matcher = Pattern.compile("name: namespace, value: (\\S+)}").matcher(Files.readString(DATA));
        Set<String> owners = new TreeSet<>();
        while (matcher.find()) {
            owners.add(matcher.group(1));
        }

        assertThat(owners).containsExactly("test-player-a", "test-player-b");
    }

    @Test
    void containsNoRealAccountNamesOrPersonalData() throws IOException {
        try (var stream = Files.walk(DB)) {
            for (Path file : stream.filter(Files::isRegularFile).toList()) {
                String content = Files.readString(file).toLowerCase(Locale.ROOT);
                assertThat(FORBIDDEN).as(file.toString()).noneMatch(content::contains);
            }
        }
    }

    private static int count(final String text, final String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
