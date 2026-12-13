/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@code price} -&gt; {@code price_money}/{@code price_influence} backfill (ADR-011,
 * ADR-028) against a real PostgreSQL schema without catalog data. Seeds its own rows covering every
 * pattern observed in the catalog data and executes {@code 2026-12-11-002-migrate.sql} twice to
 * prove exact results and idempotency.
 */
@SpringBootTest(properties = "spring.liquibase.change-log=classpath:liquibase/catalog-schema-only.yaml")
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Price split migration")
class PriceMigrationIT {

    private static final String MIGRATION = "db/changelog/2026-12-11-002-migrate.sql";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void cleanPricedTables() {
        jdbc.update("DELETE FROM torg_item");
        jdbc.update("DELETE FROM torg_vehicle");
    }

    @Test
    @DisplayName("Parses every observed price pattern into money and influence, exactly and idempotently")
    void backfillsPriceMoneyAndInfluenceExactly() throws Exception {
        Map<String, UUID> items = Map.ofEntries(
                Map.entry("plain", insertItem("2")),
                Map.entry("moneyAndInfluence", insertItem("300 (12)")),
                Map.entry("loneInfluence", insertItem("(20)")),
                Map.entry("signedLoneInfluence", insertItem("(+2)")),
                Map.entry("thousands", insertItem("2K (16)")),
                Map.entry("millions", insertItem("10M (30)")),
                Map.entry("anomalousLargeInfluence", insertItem("250 (120)")),
                Map.entry("blank", insertItem(null)));

        UUID vehicle = insertVehicle("12000000 (35)");

        for (int execution = 1; execution <= 2; execution++) {
            runMigration();

            assertPrice(items.get("plain"), "torg_item", 2L, null, execution);
            assertPrice(items.get("moneyAndInfluence"), "torg_item", 300L, 12, execution);
            assertPrice(items.get("loneInfluence"), "torg_item", null, 20, execution);
            assertPrice(items.get("signedLoneInfluence"), "torg_item", null, 2, execution);
            assertPrice(items.get("thousands"), "torg_item", 2000L, 16, execution);
            assertPrice(items.get("millions"), "torg_item", 10_000_000L, 30, execution);
            assertPrice(items.get("anomalousLargeInfluence"), "torg_item", 250L, 120, execution);
            assertPrice(items.get("blank"), "torg_item", null, null, execution);

            assertPrice(vehicle, "torg_vehicle", 12_000_000L, 35, execution);
        }
    }

    private void runMigration() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource(MIGRATION));
        }
    }

    private UUID insertItem(String price) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_item (id, name, price) VALUES (?, ?, ?)", id, "Item " + id, price);
        return id;
    }

    private UUID insertVehicle(String price) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_vehicle (id, name, \"unique\", price) VALUES (?, ?, false, ?)",
                id, "Vehicle " + id, price);
        return id;
    }

    private void assertPrice(UUID id, String table, Long expectedMoney, Integer expectedInfluence, int execution) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT price_money, price_influence FROM " + table + " WHERE id = ?", id);

        assertThat(row.get("price_money")).as("%s.price_money of %s after execution %d", table, id, execution)
                .isEqualTo(expectedMoney);
        assertThat(row.get("price_influence")).as("%s.price_influence of %s after execution %d", table, id, execution)
                .isEqualTo(expectedInfluence);
    }
}
