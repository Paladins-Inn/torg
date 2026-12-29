/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import de.paladinsinn.torg.core.persistence.history.TorgRevision;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.envers.AuditReader;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;

/**
 * The change log of an application with JPA (ADR-066): the revision entity, which is added to the entity scans of the
 * application, the lookup of the revisions, and the comparison. The schema of the application needs the changelog
 * {@code db/changelog/torg-persistence/torg-persistence.changelog.yaml}; the changelog of {@code torg-security} includes
 * it.
 */
@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass({EntityManagerFactory.class, AuditReader.class})
@ConditionalOnBean(EntityManagerFactory.class)
@EntityScan(basePackageClasses = TorgRevision.class)
public class TorgHistoryAutoConfiguration {
    @Bean
    Revisions torgRevisions(final EntityManagerFactory factory) {
        return new Revisions(SharedEntityManagerCreator.createSharedEntityManager(factory));
    }

    @Bean
    ChangeLog torgChangeLog(final EntityManagerFactory factory) {
        return new ChangeLog(SharedEntityManagerCreator.createSharedEntityManager(factory));
    }
}
