/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.data.model.EditorialIdentity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests of {@link JpaEditorialAuditAdapter} against PostgreSQL: an audit entry carries metadata only and
 * is written inside the caller's transaction, never outside of one. Every test runs in a transaction of its own that
 * is rolled back afterwards.
 */
@Transactional
class JpaEditorialAuditAdapterIT extends CodexDataPersistenceTestSupport {

    @Autowired
    private JpaEditorialAuditAdapter adapter;

    @PersistenceContext
    private EntityManager entities;

    @Test
    void entryStoresTheMetadataOfTheChange() {
        UUID actor = actor();
        UUID target = UUID.randomUUID();
        Instant before = Instant.now();

        adapter.append(actor, "race", target, "update", 3L);
        entities.flush();

        List<Object[]> rows = entities.createNativeQuery("SELECT target_category, target_id, action, "
                        + "resulting_revision, occurred_at FROM torg_editorial_audit WHERE actor_id = :actor",
                Object[].class).setParameter("actor", actor).getResultList();
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row[0]).isEqualTo("race");
            assertThat(row[1]).isEqualTo(target);
            assertThat(row[2]).isEqualTo("update");
            assertThat(((Number) row[3]).longValue()).isEqualTo(3L);
            assertThat(occurredAt(row[4])).isBetween(before.minusSeconds(1), Instant.now().plusSeconds(1));
        });
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void entryOutsideOfATransactionIsRejected() {
        UUID actor = UUID.randomUUID();
        UUID target = UUID.randomUUID();

        assertThatThrownBy(() -> adapter.append(actor, "race", target, "update", 1L))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private UUID actor() {
        EditorialIdentity identity = new EditorialIdentity("https://issuer.test", "syn-" + UUID.randomUUID(),
                "SYN-editor-" + UUID.randomUUID());
        entities.persist(identity);
        entities.flush();
        return identity.getId();
    }

    private static Instant occurredAt(Object value) {
        return switch (value) {
            case Instant instant -> instant;
            case OffsetDateTime offset -> offset.toInstant();
            case java.sql.Timestamp timestamp -> timestamp.toInstant();
            default -> throw new AssertionError("Unexpected timestamp type " + value.getClass());
        };
    }
}
