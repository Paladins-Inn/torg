/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Data check of the factions of the open data (ADR-043, ADR-047). The ids and slugs are those of the DCIS, which takes the
 * factions over by their id, so this check pins them.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Factions of the open data")
class OpenFactionsIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine")
            .withInitScript("codex-schema.sql");

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theFactionsHaveTheIdsAndSlugsOfTheDcisAndTheirPublication() {
        assertThat(jdbc.queryForList("SELECT f.slug || '|' || f.id || '|' || p.product FROM torg_faction f "
                + "JOIN torg_faction_products p ON p.faction_id = f.id ORDER BY f.slug", String.class)).containsExactly(
                "aysle|625a36ed-a02f-58d6-b526-05444c2be2bd|core-rulebook",
                "aysle-balance|4a16e17d-bc8c-54e8-bf60-59d8c4dc2d7f|sourcebook-aysle",
                "aysle-darkness|2b082b87-ccc9-5041-b79d-55be41bff625|sourcebook-aysle",
                "aysle-light|b40912b7-d12e-5930-9c28-a3a43ac5f1cc|sourcebook-aysle",
                "cyberpapacy|5ecd8ebb-3913-570f-bd1d-d1313d44dd31|core-rulebook",
                "delphi-council|d0489453-ced8-4a79-a6fd-dcdd5bbdb725|core-rulebook",
                "living-land|942cf74f-21a4-5d5c-8294-3a307aa060db|core-rulebook",
                "nile-empire|4fb48c26-0b4f-50f2-be1f-55432fe44989|core-rulebook",
                "orrorsh|9f974162-25fe-52c1-bedb-9c06e146575f|core-rulebook",
                "pan-pacifica|44bdf115-4e22-57ec-b265-62424b58daa2|core-rulebook",
                "tharkold|73e505c3-726e-57e8-81bb-d96b60180e36|core-rulebook");
    }

    @Test
    void theFactionsCarryTheTextsOfTheDcisAfterItsRenaming() {
        assertThat(jdbc.queryForList("SELECT name || '|' || system_name FROM torg_faction WHERE cosm = 'aysle' "
                + "ORDER BY slug", String.class)).containsExactly("Aysle|Rolls of the High Court",
                "Aysle Followers of Balance|Balance Chronicle", "Aysle Followers of Darkness|Darkness Tomb",
                "Aysle Followers of Light|Followers of Light Library");
        assertThat(count("text LIKE '%Council of%' AND cosm = 'aysle'")).isZero();
        assertThat(count("text IS NULL OR text = '' OR length(text) > 300")).isZero();
        assertThat(count("system_name IS NULL")).as("the Delphi Council keeps the default name of the DCIS").isOne();
    }

    @Test
    void everyFactionHasAKnownCosmAndIsNeitherDeletedNorIllustrated() {
        assertThat(count("cosm NOT IN (SELECT slug FROM torg_cosm)")).isZero();
        assertThat(count("deleted IS NOT NULL OR editorial_revision <> 0 OR logo_image_id IS NOT NULL "
                + "OR favicon_image_id IS NOT NULL OR icon_image_id IS NOT NULL")).isZero();
    }

    private int count(final String condition) {
        Integer result = jdbc.queryForObject("SELECT count(*) FROM torg_faction WHERE " + condition, Integer.class);
        return result == null ? 0 : result;
    }
}
