/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.torg.codex;

import com.zaxxer.hikari.HikariDataSource;
import de.paladinsinn.torg.codex.data.model.Shard;
import de.paladinsinn.torg.codex.data.repository.ShardRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards the reader against connection-pool exhaustion under crawler bursts: collection loads are batched,
 * the pool is sized for concurrent detail pages and fails fast, and crawlers are asked to slow down.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/reader-load-protection-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/reader-load-protection-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class ReaderLoadProtectionTest {

    private static final int BATCH_FETCH_SIZE = 100;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ShardRepository shardRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private DataSource dataSource;

    private Statistics statistics;

    @BeforeEach
    void enableStatistics() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
    }

    @AfterEach
    void disableStatistics() {
        statistics.setStatisticsEnabled(false);
        statistics.clear();
    }

    @Test
    void loadingAllShardsBatchesTheEagerElementCollections() {
        int collections = entityManagerFactory.getMetamodel().entity(Shard.class).getPluralAttributes().size();

        List<Shard> shards = transactionTemplate.execute(status -> shardRepository.findAll());

        int batches = (shards.size() + BATCH_FETCH_SIZE - 1) / BATCH_FETCH_SIZE;
        assertThat(shards).hasSizeGreaterThanOrEqualTo(5);
        assertThat(collections).isEqualTo(2);
        assertThat(statistics.getPrepareStatementCount())
                .as("one entity query plus one batched load per element collection, not one per shard")
                .isLessThanOrEqualTo(1L + (long) collections * batches);
    }

    @Test
    void connectionPoolServesTenConcurrentRequestsAndFailsFast() throws SQLException {
        HikariDataSource hikari = dataSource.unwrap(HikariDataSource.class);

        assertThat(hikari.getMaximumPoolSize()).isEqualTo(10);
        assertThat(hikari.getConnectionTimeout()).isEqualTo(5_000L);
        assertThat(hikari.getValidationTimeout()).isLessThan(hikari.getConnectionTimeout());
    }

    @Test
    void robotsTxtAsksCrawlersToSlowDownAndSkipNonCatalogPaths() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        String robots = mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andReturn().getResponse().getContentAsString();

        assertThat(robots)
                .contains("User-agent: *", "Crawl-delay: 10")
                .contains("Disallow: /api/", "Disallow: /admin/", "Disallow: /gated/", "Disallow: /library",
                        "Disallow: /login", "Disallow: /logout", "Disallow: /notifications/", "Disallow: /actuator/");
    }
}
