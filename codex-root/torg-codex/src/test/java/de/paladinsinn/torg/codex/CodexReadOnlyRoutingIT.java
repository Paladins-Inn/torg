/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex;

import de.paladinsinn.torg.codex.application.service.CatalogBrowseService;
import de.paladinsinn.torg.codex.application.service.CatalogQueryService;
import de.paladinsinn.torg.codex.application.service.CatalogReferenceQueryService;
import de.paladinsinn.torg.codex.application.service.CodexOverviewService;
import de.paladinsinn.torg.codex.application.service.DeckCatalogService;
import de.paladinsinn.torg.codex.application.service.EditorialCatalogService;
import de.paladinsinn.torg.codex.application.service.RestrictedCatalogQueryService;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPerkPersistenceAdapter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.DirectFieldAccessor;
import org.springframework.context.ApplicationContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.interceptor.BeanFactoryTransactionAttributeSourceAdvisor;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A read-only transaction runs on the read-only pool, a read-write transaction on the primary pool, and PostgreSQL
 * rejects a write in a read-only transaction (ADR-049). The controllers of the Torg Codex mark their reads with
 * {@code @Transactional(readOnly = true)}; the test runs the transactions through JPA as they do.
 */
@SpringBootTest
@Import(ReadOnlyPoolTestConfiguration.class)
class CodexReadOnlyRoutingIT {
  private static final String APPLICATION = "select current_setting('application_name')";
  private static final String READ_ONLY = "show transaction_read_only";

  @Autowired
  private PlatformTransactionManager transactions;
  @Autowired
  private DataSource dataSource;
  @Autowired
  private JpaPerkPersistenceAdapter perks;
  @Autowired
  private EditorialCatalogService editorial;
  @Autowired
  private ApplicationContext context;
  @PersistenceContext
  private EntityManager entities;

  @DynamicPropertySource
  static void readOnlyPoolUrl(final DynamicPropertyRegistry registry) {
    registry.add("torg.datasource.read-only.url", ReadOnlyPoolTestConfiguration::readOnlyUrl);
  }

  private TransactionTemplate template(final boolean readOnly) {
    TransactionTemplate template = new TransactionTemplate(transactions);
    template.setReadOnly(readOnly);
    return template;
  }

  private String query(final boolean readOnly, final String sql) {
    return template(readOnly).execute(status -> (String) entities.createNativeQuery(sql).getSingleResult());
  }

  @Test
  void aReadOnlyTransactionRunsOnTheReadOnlyPool() {
    assertThat(query(true, APPLICATION)).isEqualTo(ReadOnlyPoolTestConfiguration.READ_ONLY_APPLICATION);
    assertThat(query(true, READ_ONLY)).isEqualTo("on");
  }

  @Test
  void aReadWriteTransactionRunsOnThePrimaryPool() {
    assertThat(query(false, APPLICATION)).isNotEqualTo(ReadOnlyPoolTestConfiguration.READ_ONLY_APPLICATION);
    assertThat(query(false, READ_ONLY)).isEqualTo("off");
  }

  @Test
  void postgresRejectsAWriteInAReadOnlyTransaction() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    assertThatThrownBy(() -> template(true).executeWithoutResult(status ->
        jdbc.execute("create table read_only_probe (id int)")))
        .isInstanceOf(DataAccessException.class)
        .hasMessageContaining("read-only transaction");
  }

  private int readOnlyConnectionsDuring(final Runnable action) {
    LazyConnectionDataSourceProxy proxy = AopTestUtils.getUltimateTargetObject(dataSource);
    DataSource readOnlyPool = (DataSource) new DirectFieldAccessor(proxy).getPropertyValue("readOnlyDataSource");
    AtomicInteger connections = new AtomicInteger();
    proxy.setReadOnlyDataSource(new DelegatingDataSource(readOnlyPool) {
      @Override
      public Connection getConnection() throws SQLException {
        connections.incrementAndGet();
        return super.getConnection();
      }
    });
    try {
      action.run();
    } finally {
      proxy.setReadOnlyDataSource(readOnlyPool);
    }
    return connections.get();
  }

  /**
   * A derived query method of a Spring Data repository has no transaction of its own. The read-only transaction of the
   * adapter class makes the read go to the read-only pool. The test counts the connections that the proxy takes from
   * the read-only pool.
   */
  @Test
  void aCatalogAdapterReadsOnTheReadOnlyPool() {
    assertThat(readOnlyConnectionsDuring(() -> perks.findByCosm("core-earth"))).isGreaterThan(0);
  }

  /**
   * The editorial ports are read-write ports, so their use case runs in a read-write transaction and its catalog reads,
   * which the read-only adapters serve otherwise, use the primary pool. A query port reads only. The test asks the
   * transaction attribute source of the advisor, because an editorial method needs the permissions of an editor.
   */
  @Test
  void theEditorialPortsReadAndWriteAndTheQueryPortsOnlyRead() throws NoSuchMethodException {
    var advisor = context.getBean("torgUseCaseTransactionAdvisor", BeanFactoryTransactionAttributeSourceAdvisor.class);
    var attributes = ((TransactionInterceptor) advisor.getAdvice()).getTransactionAttributeSource();

    assertThat(attributes.getTransactionAttribute(EditorialCatalogService.class.getMethod("search", String.class,
        String.class, int.class, int.class), EditorialCatalogService.class).isReadOnly()).isFalse();
    assertThat(attributes.getTransactionAttribute(CodexOverviewService.class.getMethod("loadOverview"),
        CodexOverviewService.class).isReadOnly()).isTrue();
  }

  @Test
  void everyUseCaseClassRunsInTransactions() {
    assertThat(context.getBeansOfType(CatalogQueryService.class)).isNotEmpty();
    assertThat(List.of(CatalogQueryService.class, RestrictedCatalogQueryService.class, CatalogBrowseService.class,
        CatalogReferenceQueryService.class, CodexOverviewService.class, DeckCatalogService.class,
        EditorialCatalogService.class))
        .allSatisfy(type -> assertThat(context.getBeansOfType(type).values())
            .isNotEmpty().allSatisfy(bean -> assertThat(AopUtils.isAopProxy(bean)).isTrue()));
  }
}
