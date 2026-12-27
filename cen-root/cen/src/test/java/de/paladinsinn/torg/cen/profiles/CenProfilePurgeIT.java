/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.config.CenProfilePurgeConfiguration;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The purge of closed user profiles in CEN (ADR-064, ADR-065) end to end on PostgreSQL: a due profile is deleted, and
 * its user name leaves the images of the articles, which stay; a profile on retention hold, a profile before its purge
 * time, and an active profile stay with their images. The data is synthetic and generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenProfilePurgeIT {
    @Autowired
    private ProfilePurgeJob job;
    @Autowired
    private ImageCommand images;
    @Autowired
    private ImageQuery stored;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> profiles = new ArrayList<>();
    private final List<UUID> uploads = new ArrayList<>();

    @AfterEach
    void removeData() {
        uploads.forEach(image -> jdbc.update("DELETE FROM torg_image WHERE id = ?", image));
        profiles.forEach(profile -> jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile));
    }

    private UUID profile(final String purgeAfter, final boolean hold) {
        UUID id = UUID.randomUUID();
        profiles.add(id);
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name, name,"
                + " publicly_visible, closed_at, purge_after, retention_hold) VALUES (?, 0, now(), now(),"
                + " 'https://sso.example.invalid/realms/syn', ?, ?, 'SYN Editor', false, "
                + (purgeAfter == null ? "NULL, NULL" : "now() - interval '3 years', now() + interval '" + purgeAfter + "'")
                + ", ?)", id, "sub-" + id, userName(id), hold);
        return id;
    }

    private static String userName(final UUID profile) {
        return "syn-purge-" + profile;
    }

    private UUID image(final UUID profile) {
        UUID id = images.upload(EditorNewsData.png(4, 4), new ImageCaller(userName(profile), false)).getId();
        uploads.add(id);
        return id;
    }

    private String owner(final UUID image) {
        return stored.findById(image).orElseThrow().getOwner();
    }

    private int count(final UUID profile) {
        return jdbc.queryForObject("SELECT count(*) FROM torg_user_profile WHERE id = ?", Integer.class, profile);
    }

    @Test
    void aDueProfileIsDeletedAndItsUserNameLeavesTheImages() {
        UUID due = profile("-1 day", false);
        List<UUID> kept = List.of(profile("-1 day", true), profile("1 day", false), profile(null, false));
        UUID image = image(due);
        List<UUID> others = kept.stream().map(this::image).toList();

        assertThat(job.run()).isEqualTo(new ProfilePurgeJob.Result(1, 1, 0));

        assertThat(count(due)).isZero();
        assertThat(owner(image)).isEqualTo(CenProfilePurgeHook.DELETED_OWNER);
        for (int index = 0; index < kept.size(); index++) {
            assertThat(count(kept.get(index))).isEqualTo(1);
            assertThat(owner(others.get(index))).isEqualTo(userName(kept.get(index)));
        }
        assertThat(job.run()).isEqualTo(new ProfilePurgeJob.Result(0, 0, 0));
    }

    @Test
    void theSwitchTurnsTheScheduledJobOff() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(CenProfilePurgeConfiguration.class)
                .withBean(AccountLifecycle.class, () -> mock(AccountLifecycle.class))
                .withBean(UserProfilePersistencePort.class, () -> mock(UserProfilePersistencePort.class))
                .withBean(ImageCommand.class, () -> mock(ImageCommand.class));

        runner.run(context -> assertThat(context).hasSingleBean(ProfilePurgeJob.class));
        runner.withPropertyValues("cen.profile-purge.enabled=false").run(context -> assertThat(context)
                .doesNotHaveBean(ProfilePurgeJob.class).hasSingleBean(CenProfilePurgeHook.class));
    }
}
