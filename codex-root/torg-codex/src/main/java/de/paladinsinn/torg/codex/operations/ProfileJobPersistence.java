/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.data.adapter.out.account.JpaFormerIdentityAdapter;
import de.paladinsinn.torg.core.content.image.TorgImagesAutoConfiguration;
import de.paladinsinn.torg.core.persistence.TorgHistoryAutoConfiguration;
import de.paladinsinn.torg.core.security.autoconfigure.TorgSecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Import;

/**
 * The persistence of the account jobs (ADR-064): the data source, JPA, the transactions, the user profiles of
 * torg-security with its field encryption, the change log of torg-persistence, which the purge cleans (ADR-066), the images
 * of torg-content, whose owner the purge replaces, and the former editorial identities. The job runs with the configuration
 * of the application, so {@code torg.security.enabled} and the keys of {@code torg.encryption} come from the profiles
 * {@code sso} and {@code encryption}; without them the job does not start.
 */
@ImportAutoConfiguration({DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class,
        TransactionAutoConfiguration.class, TorgHistoryAutoConfiguration.class, TorgImagesAutoConfiguration.class,
        TorgSecurityAutoConfiguration.class})
@Import(JpaFormerIdentityAdapter.class)
class ProfileJobPersistence {
}
