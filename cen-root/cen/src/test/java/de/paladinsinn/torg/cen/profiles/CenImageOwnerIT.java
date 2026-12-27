/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.cen.EditorNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The owner of the images of CEN end to end on PostgreSQL (ADR-042, ADR-064, ADR-065): the user profile owns its uploads
 * across a change of the user name and until its purge, a new user with the freed name owns nothing, and an editor
 * without a profile never owns an image. The data is synthetic and generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenImageOwnerIT {
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private ImageCallerResolver callers;
    @Autowired
    private ImageCommand images;
    @Autowired
    private ImageQuery stored;
    @Autowired
    private JdbcTemplate jdbc;

    private final String run = UUID.randomUUID().toString();
    private final String oldName = "syn-old-" + run;
    private final List<UUID> profiles = new ArrayList<>();
    private final List<UUID> uploads = new ArrayList<>();

    @AfterEach
    void removeData() {
        uploads.forEach(image -> jdbc.update("DELETE FROM torg_image WHERE id = ?", image));
        profiles.forEach(profile -> jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile));
    }

    @Test
    void theImagesFollowTheRenamedUserAndNotTheFreedName() {
        UUID renamed = signIn("renamed", oldName);
        UUID image = upload(caller(oldName, new UserProfileAuthority(renamed)));
        assertThat(signIn("renamed", "syn-new-" + run)).as("the same profile").isEqualTo(renamed);
        UUID newcomer = signIn("newcomer", oldName);
        ImageCaller freedName = caller(oldName, new UserProfileAuthority(newcomer));
        assertThatThrownBy(() -> images.delete(image, freedName)).isInstanceOf(ImageAccessDeniedException.class);
        UUID own = upload(freedName);

        purge(newcomer);
        assertThat(owner(own)).isEqualTo(ImageCaller.NOBODY);
        assertThat(owner(image)).as("the purge of the newcomer does not touch it").isEqualTo(renamed.toString());

        purge(renamed);
        assertThat(owner(image)).isEqualTo(ImageCaller.NOBODY);
    }

    @Test
    void editorsWithoutAnActiveProfileNeverShareAnImage() {
        UUID image = upload(caller("syn-first"));
        assertThat(owner(image)).isEqualTo(ImageCaller.NOBODY);

        for (ImageCaller other : List.of(caller("syn-first"), caller("syn-second"),
                caller("syn-locked", new UserProfileAuthority(UUID.randomUUID(), false)))) {
            assertThatThrownBy(() -> images.delete(image, other)).isInstanceOf(ImageAccessDeniedException.class);
        }
    }

    private ImageCaller caller(final String name, final GrantedAuthority... authorities) {
        return callers.resolve(new TestingAuthenticationToken(name, "n/a", List.of(authorities)), false);
    }

    private UUID signIn(final String person, final String userName) {
        UUID id = login.signIn(new LoginIdentity("https://sso.example.invalid/realms/syn", "sub-" + person + "-" + run,
                userName, "SYN " + person, null, Set.of(), null)).profileId();
        profiles.add(id);
        return id;
    }

    private UUID upload(final ImageCaller caller) {
        UUID id = images.upload(EditorNewsData.png(4, 4), caller).getId();
        uploads.add(id);
        return id;
    }

    private void purge(final UUID profile) {
        jdbc.update("UPDATE torg_user_profile SET closed_at = now() - interval '4 years',"
                + " purge_after = now() - interval '1 year' WHERE id = ?", profile);
        assertThat(lifecycle.purge(profile)).isTrue();
    }

    private String owner(final UUID image) {
        return stored.findById(image).orElseThrow().getOwner();
    }
}
