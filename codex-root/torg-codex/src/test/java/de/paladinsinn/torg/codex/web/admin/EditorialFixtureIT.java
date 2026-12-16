/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;

/** Smoke test for the editorial SQL fixtures against the catalog schema without imports. */
@Import(TestcontainersConfiguration.class)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
@SpringBootTest(properties = "spring.liquibase.change-log=classpath:liquibase/catalog-schema-only.yaml")
@Sql(scripts = {"/sql/editorial-fixture-suite.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-fixture-suite.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
class EditorialFixtureIT {
    private final EntityManager entities;

    @Test
    void suppliesSharedSpellsWithAndWithoutMarkerDependencies() {
        assertThat(entities.createQuery("""
                SELECT s.text FROM Spell s
                WHERE 'fixture-a' MEMBER OF s.products AND 'fixture-b' MEMBER OF s.products
                ORDER BY s.name
                """, String.class).getResultList()).containsExactly("Plain draft.",
                "Draft. <IF:fixture-b>Owned passage.</IF><IF:!fixture-b>Alternative.</IF>");
    }
}
