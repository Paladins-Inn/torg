/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.web.admin.EditorialTestSupport;
import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.image.ImageController;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The owner of the images of the Torg Codex end to end on PostgreSQL (ADR-042, ADR-064): the user profile owns its
 * uploads across a change of the user name and until its purge, a new user with the freed name owns nothing, and a caller
 * without a profile never owns an image. All data is synthetic.
 */
class CodexImageOwnerIT extends EditorialTestSupport {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 7, 7, 7};

    @Autowired
    private ImageController controller;
    @Autowired
    private ImageCommand images;
    @Autowired
    private ImageQuery stored;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private JdbcTemplate jdbc;

    private final String run = UUID.randomUUID().toString();
    private final String oldName = "syn-old-" + run;
    private final List<UUID> profiles = new ArrayList<>();
    private final List<UUID> uploads = new ArrayList<>();

    @AfterEach
    void removeData() {
        RequestContextHolder.resetRequestAttributes();
        uploads.forEach(image -> jdbc.update("DELETE FROM torg_image WHERE id = ?", image));
        profiles.forEach(profile -> jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile));
    }

    @Test
    void theProfileOwnsItsImagesAcrossARenameAndTheFreedNameOwnsNothing() throws Exception {
        UUID user = signIn("renamed", oldName);
        UUID image = upload(user(oldName, new UserProfileAuthority(user)));
        assertThat(owner(image)).isEqualTo(user.toString());

        assertThat(signIn("renamed", "syn-new-" + run)).isEqualTo(user);
        UUID newcomer = signIn("newcomer", oldName);
        ImageCaller freedName = caller(oldName, new UserProfileAuthority(newcomer));
        assertThatThrownBy(() -> images.delete(image, freedName)).isInstanceOf(ImageAccessDeniedException.class);

        jdbc.update("UPDATE torg_user_profile SET closed_at = now() - interval '4 years',"
                + " purge_after = now() - interval '1 year' WHERE id = ?", user);
        assertThat(lifecycle.purge(user)).isTrue();
        assertThat(owner(image)).as("nothing of the profile stays behind").isEqualTo(ImageCaller.NOBODY);
        assertThatThrownBy(() -> images.delete(image, freedName)).isInstanceOf(ImageAccessDeniedException.class);
    }

    @Test
    void callersWithoutAnActiveProfileNeverShareAnImage() throws Exception {
        UUID image = upload(user("syn-first"));
        assertThat(owner(image)).isEqualTo(ImageCaller.NOBODY);

        for (ImageCaller other : List.of(caller("syn-first"), caller("syn-second"), caller(ImageCaller.NOBODY),
                caller("syn-locked", new UserProfileAuthority(UUID.randomUUID(), false)))) {
            assertThatThrownBy(() -> images.delete(image, other)).isInstanceOf(ImageAccessDeniedException.class);
        }
    }

    @Test
    void anImageThatAnOlderInstanceStoredWithTheUserNameBelongsToItsUserInTheTransition() throws Exception {
        UUID image = upload(user("syn-any"));
        jdbc.update("UPDATE torg_image SET owner_name = ? WHERE id = ?", oldName, image);
        UUID user = signIn("legacy", oldName);

        ImageCaller other = caller("syn-other", new UserProfileAuthority(UUID.randomUUID()));
        assertThatThrownBy(() -> images.delete(image, other)).isInstanceOf(ImageAccessDeniedException.class);
        assertThatNoException().isThrownBy(
                () -> images.delete(image, caller(oldName, new UserProfileAuthority(user))));
        assertThat(stored.findById(image)).isEmpty();
    }

    private static Authentication user(final String name, final GrantedAuthority... authorities) {
        return new TestingAuthenticationToken(name, "n/a", List.of(authorities));
    }

    private static ImageCaller caller(final String name, final GrantedAuthority... authorities) {
        return CodexImageConfiguration.imageCaller(user(name, authorities), false);
    }

    private UUID signIn(final String person, final String userName) {
        UUID id = login.signIn(new LoginIdentity("https://sso.example.invalid/realms/syn", "sub-" + person + "-" + run,
                userName, "SYN " + person, null, Set.of(), null)).profileId();
        profiles.add(id);
        return id;
    }

    private UUID upload(final Authentication user) throws Exception {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        Map<?, ?> answer = (Map<?, ?>) controller.upload(new MockMultipartFile("file", PNG), user).getBody();
        UUID id = UUID.fromString((String) answer.get("id"));
        uploads.add(id);
        return id;
    }

    private String owner(final UUID image) {
        return stored.findById(image).orElseThrow().getOwner();
    }
}
