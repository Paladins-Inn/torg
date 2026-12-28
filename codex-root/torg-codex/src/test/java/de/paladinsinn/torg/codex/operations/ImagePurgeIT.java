/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.web.admin.EditorialTestSupport;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeJob;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The images of a purged user profile in the running Torg Codex (ADR-042, ADR-064) on PostgreSQL: they stay without an
 * owner, the images of others are untouched, and the change belongs to the transaction of the purge.
 * {@link ProfileAccountJobsIT} runs the command-line job. All data is synthetic.
 */
class ImagePurgeIT extends EditorialTestSupport {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn-images";

    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private ProfilePurgeJob job;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactions;

    private final List<UUID> images = new ArrayList<>();

    @AfterEach
    void removeData() {
        images.forEach(image -> jdbc.update("DELETE FROM torg_image WHERE id = ?", image));
        jdbc.update("DELETE FROM torg_user_profile WHERE issuer = ?", ISSUER);
    }

    private UUID dueProfile(final String userName) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name,"
                + " closed_at, purge_after) VALUES (?, 0, now(), now(), ?, ?, ?, now() - interval '4 years',"
                + " now() - interval '1 year')", id, ISSUER, "sub-" + id, userName == null ? "syn-" + id : userName);
        return id;
    }

    private UUID image(final String owner) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_image (id, owner_name, content_type, size_bytes, sha256, created, data)"
                + " VALUES (?, ?, 'image/png', 1, 'syn', now(), '\\x00')", id, owner);
        images.add(id);
        return id;
    }

    private String owner(final UUID image) {
        return jdbc.queryForObject("SELECT owner_name FROM torg_image WHERE id = ?", String.class, image);
    }

    private boolean exists(final UUID profile) {
        return jdbc.queryForObject("SELECT count(*) FROM torg_user_profile WHERE id = ?", Integer.class, profile) == 1;
    }

    @Test
    void theImagesStayWithoutAnOwnerAndThoseOfOthersAreUnchanged() {
        String other = UUID.randomUUID().toString();
        // A user who chose the ID of another profile as user name releases none of its images.
        UUID profile = dueProfile(other);
        UUID named = dueProfile("syn-old-owner");
        UUID owned = image(profile.toString());
        UUID stored = image("syn-old-owner");
        UUID foreign = image(other);

        assertThat(job.purge().purged()).isEqualTo(2);

        assertThat(exists(profile)).isFalse();
        assertThat(exists(named)).isFalse();
        assertThat(owner(owned)).isEqualTo(ImageCaller.NOBODY);
        assertThat(owner(stored)).as("the user name that an older instance stored").isEqualTo(ImageCaller.NOBODY);
        assertThat(owner(foreign)).isEqualTo(other);
    }

    @Test
    void theOwnerComesBackWhenThePurgeIsRolledBack() {
        UUID profile = dueProfile(null);
        UUID image = image(profile.toString());

        new TransactionTemplate(transactions).executeWithoutResult(transaction -> {
            transaction.setRollbackOnly();
            assertThat(lifecycle.purge(profile)).isTrue();
        });

        assertThat(exists(profile)).isTrue();
        assertThat(owner(image)).isEqualTo(profile.toString());
    }

    @Test
    void aProfileWhoseImagesCannotBeReleasedStays() {
        UUID profile = dueProfile(null);
        UUID image = image(profile.toString());
        // The database refuses the new owner, so the step fails.
        jdbc.execute("ALTER TABLE torg_image ADD CONSTRAINT syn_refuse CHECK (owner_name <> '" + ImageCaller.NOBODY
                + "') NOT VALID");
        try {
            assertThatThrownBy(() -> lifecycle.purge(profile)).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(1, 0, 1));
        } finally {
            jdbc.execute("ALTER TABLE torg_image DROP CONSTRAINT syn_refuse");
        }

        assertThat(exists(profile)).isTrue();
        assertThat(owner(image)).isEqualTo(profile.toString());
    }
}
