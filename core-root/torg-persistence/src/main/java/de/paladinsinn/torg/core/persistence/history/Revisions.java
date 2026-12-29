/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import jakarta.persistence.EntityManager;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.engine.spi.SessionImplementor;
import org.hibernate.engine.spi.TransactionCompletionCallbacks;
import org.hibernate.envers.AuditReaderFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The revisions of the change log (ADR-066): finds the revision of the running action, and removes a user profile from the
 * revisions at its purge.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class Revisions {
    private static final Supplier<Long> NONE = () -> null;

    @NonNull
    private final EntityManager entityManager;

    /**
     * Finds the revision of the current transaction. Envers gives it a number just before the commit, and only if the
     * transaction changed an audited object. So the number is known after the commit. This method never fails, because the
     * history never prevents an action (ADR-053).
     *
     * @return the number of the revision, to be asked after the commit; it gives {@code null} without a transaction and for
     *         a transaction that changed no audited object.
     */
    public Supplier<Long> current() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            return NONE;
        }
        try {
            return revision()::getId;
        } catch (RuntimeException failure) {
            log.warn("No revision of the change log for the history. error={}", failure.getClass().getName());
            return NONE;
        }
    }

    /**
     * Reserves the number of the revision of the current transaction, for an entry that belongs to the transaction itself, such
     * as a legal entry (ADR-053). Envers stores the revision before the commit, as always, so the caller may still clear the
     * persistence context.
     *
     * @return the number of the revision.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Long reserved() {
        TorgRevision revision = revision();
        if (revision.getId() == null) {
            revision.setId((Long) entityManager.createNativeQuery("SELECT nextval('" + RevisionNumberGenerator.SEQUENCE
                    + "')", Long.class).getSingleResult());
        }
        return revision.getId();
    }

    /**
     * Removes user profiles from every revision (ADR-064, ADR-066); joins the transaction of the purge.
     *
     * @param profiles the ids of the purged profiles; not empty.
     * @return the number of changed revisions.
     */
    @Transactional
    public int removeActors(final Collection<UUID> profiles) {
        int changed = entityManager.createQuery(
                        "UPDATE TorgRevision r SET r.actorProfileId = NULL WHERE r.actorProfileId IN :profiles")
                .setParameter("profiles", profiles).executeUpdate();
        log.debug("Removed purged user profiles from the revisions. revisions={}", changed);
        return changed;
    }

    /**
     * Runs an erasure of former values at the end of the current transaction, after Hibernate Envers has written the audit
     * rows of this transaction. So the erasure also reaches the rows that the present change adds, for example a removed
     * value of a collection. The changes MUST come before this call.
     *
     * @param erasure the statements that clean the audit tables.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void afterAuditRows(final Runnable erasure) {
        // Envers joins the end of the transaction when the first audited change reaches the database.
        entityManager.flush();
        entityManager.unwrap(SessionImplementor.class).getActionQueue().registerCallback(
                (TransactionCompletionCallbacks.BeforeCompletionCallback) session -> erasure.run());
    }

    /** The revision of the transaction, not stored yet. */
    private TorgRevision revision() {
        return AuditReaderFactory.get(entityManager).getCurrentRevision(TorgRevision.class, false);
    }
}
