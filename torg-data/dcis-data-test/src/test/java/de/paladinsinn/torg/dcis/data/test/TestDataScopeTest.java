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
 * Scope check of the synthetic test data (ADR-047, testing concept): fixed counts, invented owners, the synthetic
 * article of the home page, and no real account names or personal data.
 */
class TestDataScopeTest {
    private static final Path DB = Path.of("src", "main", "resources", "db");
    private static final Path ARTICLES = Path.of("src", "main", "resources", "articles");
    private static final Path DATA = DB.resolve("load").resolve("dcis-test-operatives.yaml");
    private static final Path FACTIONS = DB.resolve("load").resolve("dcis-test-factions.yaml");
    private static final Path PROFILES = DB.resolve("load").resolve("dcis-test-user-profiles.yaml");
    private static final String PLAYER_A = "90000000-0000-4000-8000-000000000001";
    private static final String PLAYER_B = "90000000-0000-4000-8000-000000000002";
    private static final String COMMANDER = "90000000-0000-4000-8000-000000000003";
    private static final Set<String> FORBIDDEN = Set.of("klenkes74", "rlichti", "roland", "lichti", "kaiserpfalz");

    @Test
    void holdsExactlyTheExpectedDataFile() throws IOException {
        try (var stream = Files.list(DB.resolve("load"))) {
            assertThat(stream.map(path -> path.getFileName().toString()).toList())
                    .containsExactlyInAnyOrder("dcis-test-campaign.yaml", "dcis-test-campaign-object.yaml", "dcis-test-cosms.yaml",
                            "dcis-test-factions.yaml",
                            "dcis-test-operatives.yaml", "dcis-test-torg-user-profiles.yaml",
                            "dcis-test-user-profiles.yaml");
        }
    }

    @Test
    void holdsFourOperativesAndNoEntriesOfTheFormerPersonnelFile() throws IOException {
        String data = Files.readString(DATA);

        assertThat(count(data, "tableName: dcis_operative\\n")).isEqualTo(4);
        // the former personnel file is gone (ADR-033): its table is dropped by the schema
        assertThat(count(data, "tableName: dcis_operative_history\\n")).isZero();
    }

    @Test
    void holdsOneMissionBriefingDebriefNoteAndReportOfTheInventedCommander() throws IOException {
        String data = Files.readString(DB.resolve("load").resolve("dcis-test-campaign.yaml"));

        assertThat(count(data, "tableName: dcis_mission\\n")).isEqualTo(1);
        assertThat(count(data, "tableName: dcis_mission_faction\\n")).isEqualTo(2);
        assertThat(count(data, "tableName: dcis_briefing\\n")).isEqualTo(1);
        assertThat(count(data, "tableName: dcis_briefing_participant\\n")).isEqualTo(2);
        assertThat(count(data, "tableName: dcis_debrief\\n")).isEqualTo(1);
        assertThat(count(data, "tableName: dcis_operative_debrief\\n")).isEqualTo(1);
        assertThat(count(data, "tableName: dcis_note_to_operatives\\n")).isEqualTo(1);
        assertThat(count(data, "tableName: dcis_report\\n")).isEqualTo(1);
        assertThat(count(data, "tableName: dcis_report_participant\\n")).isEqualTo(1);
        // the user profile of the invented commander commands the briefing and the report (ADR-056)
        assertThat(count(data, "name: commander_profile_id, value: \"" + COMMANDER + "\"}")).isEqualTo(2);
    }

    @Test
    void holdsTheSeedFactionAndTwoInventedFactions() throws IOException {
        String data = Files.readString(FACTIONS);
        Matcher matcher = Pattern.compile("name: slug, value: (\\S+)}").matcher(data);
        Set<String> slugs = new TreeSet<>();
        while (matcher.find()) {
            slugs.add(matcher.group(1));
        }

        assertThat(count(data, "tableName: dcis_faction\\n")).isEqualTo(3);
        assertThat(slugs).containsExactly("delphi-council", "other-faction", "synthetic-faction");
        assertThat(data).contains("name: cosm, value: core-earth").contains("name: cosm, value: tharkold");
    }

    @Test
    void theOperativesBelongToTwoInventedPlayers() throws IOException {
        Matcher matcher = Pattern.compile("name: owner_profile_id, value: \"(\\S+)\"}")
                .matcher(Files.readString(DATA));
        Set<String> owners = new TreeSet<>();
        while (matcher.find()) {
            owners.add(matcher.group(1));
        }

        assertThat(owners).containsExactly(PLAYER_A, PLAYER_B);
    }

    @Test
    void holdsTheUserProfilesOfTheTwoInventedPlayersAndTheInventedCommander() throws IOException {
        String data = Files.readString(PROFILES);
        Matcher matcher = Pattern.compile("name: user_name, value: (\\S+)}").matcher(data);
        Set<String> userNames = new TreeSet<>();
        while (matcher.find()) {
            userNames.add(matcher.group(1));
        }

        assertThat(count(data, "tableName: dcis_user_profile\\n")).isEqualTo(3);
        assertThat(userNames).containsExactly("test-commander", "test-player-a", "test-player-b");
        assertThat(data).contains(PLAYER_A, PLAYER_B, COMMANDER)
                // no personal data: no email address and no Discord ID, which the DCIS stores encrypted (ADR-009)
                .doesNotContain("name: email").doesNotContain("name: discord_id");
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

    @Test
    void holdsOnlyTheSyntheticArticleOfTheHomePageWithoutRealNames() throws IOException {
        try (var stream = Files.list(ARTICLES)) {
            assertThat(stream.map(path -> path.getFileName().toString()).toList()).containsExactly("home.md");
        }
        String content = Files.readString(ARTICLES.resolve("home.md"));

        // the front matter of a file-based article (ADR-054) and a synthetic text
        assertThat(content).startsWith("---\n").contains("\nid: ").contains("\ntitle: ").contains("Synthetic");
        assertThat(FORBIDDEN).noneMatch(content.toLowerCase(Locale.ROOT)::contains);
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
