/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The owner of the images of the DCIS end to end on PostgreSQL (ADR-042, ADR-064): the user profile owns its uploads
 * across a change of the user name, the purge of the profile deletes its portraits and releases the other images, a new
 * user with the freed name owns nothing, and a caller without a profile never owns an image. The test uses and removes
 * only its own synthetic data (ADR-050).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisImageOwnerIT {
    private static final String FACTION = "delphi-council";
    /** A synthetic PNG image of one pixel. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg==");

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
    private OperativePortraitPort portraits;
    @Autowired
    private FactionImageCommand factionImages;
    @Autowired
    private OperativePersistencePort operatives;
    @Autowired
    private OperativeCommand command;
    @Autowired
    private OperativeOwnerCommand owners;
    @Autowired
    private JdbcTemplate jdbc;

    private final String run = UUID.randomUUID().toString();
    private final String oldName = "syn-old-" + run;
    private final String newName = "syn-new-" + run;
    private final List<UUID> profileIds = new ArrayList<>();
    private final List<UUID> operativeIds = new ArrayList<>();
    private final List<UUID> imageIds = new ArrayList<>();

    @AfterEach
    void removeTestData() {
        for (UUID operative : operativeIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", operative);
            jdbc.update("DELETE FROM dcis_operative WHERE id = ?", operative);
        }
        imageIds.forEach(image -> jdbc.update("DELETE FROM torg_image WHERE id = ?", image));
        profileIds.forEach(profile -> jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile));
    }

    @Test
    void aRenamedUserKeepsTheImagesAndThePurgeReleasesThem() {
        UUID user = signIn("renamed", oldName);
        UUID portrait = upload(caller(oldName, user));
        UUID unused = upload(caller(oldName, user));
        UUID written = legacy(newName);
        UUID other = signIn("other", "syn-other-" + run);
        UUID foreign = upload(caller("syn-other-" + run, other));
        Operative operative = operatives.save(Operative.builder().faction(FACTION).owner(user)
                .name("Syn Owner Operative " + run).cosm("core-earth").portraitUrl(url(portrait))
                .created(OffsetDateTime.now(ZoneOffset.UTC)).build());
        operativeIds.add(operative.getId());

        assertThat(signIn("renamed", newName)).as("the same profile").isEqualTo(user);

        assertThat(List.of(owner(portrait), owner(unused))).containsOnly(user.toString());
        assertThat(portraits.isUploadedBy(url(unused), user)).isTrue();
        assertThat(portraits.isUploadedBy(url(unused), other)).isFalse();

        purge(user);

        assertThat(stored.findById(portrait)).as("the purge deletes the portrait of its owner").isEmpty();
        assertThat(operatives.findById(operative.getId()).orElseThrow().getPortraitUrl()).isNull();
        assertThat(owner(unused)).isEqualTo(ImageCaller.NOBODY);
        assertThat(owner(written)).as("an older instance stored the user name").isEqualTo(ImageCaller.NOBODY);
        assertThat(owner(foreign)).isEqualTo(other.toString());
    }

    @Test
    void thePortraitOfAnAssignedOperativeBelongsToTheNewOwnerWhoDeletesItWithTheOperative() {
        UUID former = signIn("former", oldName);
        UUID owner = signIn("owner", newName);
        UUID portrait = upload(caller(oldName, former));
        Operative operative = operatives.save(Operative.builder().faction(FACTION).owner(former)
                .name("Syn Assigned Operative " + run).cosm("core-earth").portraitUrl(url(portrait))
                .created(OffsetDateTime.now(ZoneOffset.UTC)).build());
        operativeIds.add(operative.getId());

        owners.assignOwner(FACTION, operative.getId(), owner, null,
                new OperativeCaller("syn-orga", Set.of("ORGA"), former));
        assertThat(owner(portrait)).isEqualTo(owner.toString());
        refused(portrait, caller(oldName, former));

        command.pseudonymize(FACTION, operative.getId(), new OperativeCaller(newName, Set.of("HANDLER"), owner));
        assertThat(stored.findById(portrait)).as("deleted with the data of the operative").isEmpty();
    }

    /** The new owner never owns, and so never deletes, an image that somebody else still shows (ADR-042). */
    @Test
    void aSharedPortraitIsCopiedForTheNewOwnerAndSurvivesTheDeletionOfTheOperative() {
        UUID former = signIn("former", oldName);
        UUID owner = signIn("owner", newName);
        UUID shared = upload(caller(oldName, former));
        List<UUID> ids = new ArrayList<>();
        for (String name : List.of("Assigned", "Kept")) {
            ids.add(operatives.save(Operative.builder().faction(FACTION).owner(former).name("Syn " + name + " " + run)
                    .cosm("core-earth").portraitUrl(url(shared)).created(OffsetDateTime.now(ZoneOffset.UTC)).build())
                    .getId());
        }
        operativeIds.addAll(ids);

        String portrait = owners.assignOwner(FACTION, ids.getFirst(), owner, null,
                new OperativeCaller("syn-orga", Set.of("ORGA"), former)).getPortraitUrl();
        UUID copy = UUID.fromString(portrait.substring("/images/".length()));
        imageIds.add(copy);

        assertThat(copy).isNotEqualTo(shared);
        assertThat(owner(copy)).isEqualTo(owner.toString());
        assertThat(stored.findById(copy).orElseThrow().getData()).isEqualTo(PNG);
        assertThat(owner(shared)).as("the shared image stays with its owner").isEqualTo(former.toString());
        refused(shared, caller(newName, owner));

        command.pseudonymize(FACTION, ids.getFirst(), new OperativeCaller(newName, Set.of("HANDLER"), owner));
        assertThat(stored.findById(copy)).isEmpty();
        assertThat(stored.findById(shared)).as("the other operative still shows it").isPresent();
        assertThat(operatives.findById(ids.getLast()).orElseThrow().getPortraitUrl()).isEqualTo(url(shared));
    }

    @Test
    void aNewUserWithTheFreedNameDoesNotOwnTheImages() {
        UUID renamed = signIn("renamed", oldName);
        UUID image = upload(caller(oldName, renamed));
        signIn("renamed", newName);
        UUID newcomer = signIn("newcomer", oldName);

        refused(image, caller(oldName, newcomer));
        assertThat(portraits.isUploadedBy(url(image), newcomer)).isFalse();
        notAttachable(image, new OperativeCaller(oldName, Set.of("ORGA"), newcomer));

        purge(newcomer);
        assertThat(owner(image)).as("the purge of the newcomer does not touch it").isEqualTo(renamed.toString());
    }

    @Test
    void callersWithoutAnActiveProfileNeverShareAnImage() {
        UUID image = upload(caller("syn-first-" + run, null));
        assertThat(owner(image)).isEqualTo(ImageCaller.NOBODY);

        refused(image, caller("syn-first-" + run, null));
        refused(image, caller("syn-second-" + run, null));
        refused(image, callers.resolve(user("syn-locked", new UserProfileAuthority(UUID.randomUUID(), false)), false));
        notAttachable(image, new OperativeCaller("syn-first-" + run, Set.of("ORGA")));
    }

    @Test
    void anImageThatAnOlderInstanceStoredWithTheUserNameBelongsToItsUserInTheTransition() {
        UUID user = signIn("legacy", oldName);
        UUID image = legacy(oldName);

        refused(image, caller("syn-other-" + run, UUID.randomUUID()));
        assertThat(portraits.isUploadedBy(url(image), user)).isTrue();
        images.delete(image, caller(oldName, user));
        assertThat(stored.findById(image)).isEmpty();
    }

    /** A foreign image never becomes the logo of a faction. */
    private void notAttachable(final UUID image, final OperativeCaller caller) {
        List<FactionImageChange> change = List.of(FactionImageChange.attach(FactionImageKind.LOGO, image, "Syn"));
        assertThatThrownBy(() -> factionImages.changeImagesBySlug(FACTION, change, null, caller))
                .isInstanceOf(InvalidFactionException.class);
    }

    private void refused(final UUID image, final ImageCaller caller) {
        assertThatThrownBy(() -> images.delete(image, caller)).isInstanceOf(ImageAccessDeniedException.class);
    }

    private static TestingAuthenticationToken user(final String name, final GrantedAuthority... authorities) {
        return new TestingAuthenticationToken(name, "n/a", List.of(authorities));
    }

    private ImageCaller caller(final String name, final UUID profile) {
        return callers.resolve(profile == null ? user(name) : user(name, new UserProfileAuthority(profile)), false);
    }

    private UUID signIn(final String person, final String userName) {
        UUID id = login.signIn(new LoginIdentity(TestUserProfiles.ISSUER, "sub-" + person + "-" + run, userName,
                "SYN " + person, null, Set.of("handler"), null)).profileId();
        profileIds.add(id);
        return id;
    }

    private UUID upload(final ImageCaller caller) {
        UUID id = images.upload(PNG, caller).getId();
        imageIds.add(id);
        return id;
    }

    /** An image as an older instance stores it: with the user name as owner. */
    private UUID legacy(final String userName) {
        UUID id = upload(new ImageCaller(null, false));
        jdbc.update("UPDATE torg_image SET owner_name = ? WHERE id = ?", userName, id);
        return id;
    }

    private void purge(final UUID profile) {
        jdbc.update("UPDATE torg_user_profile SET closed_at = now() - interval '4 years',"
                + " purge_after = now() - interval '1 year' WHERE id = ?", profile);
        assertThat(lifecycle.purge(profile)).isTrue();
    }

    private static String url(final UUID image) {
        return "/images/" + image;
    }

    private String owner(final UUID image) {
        return stored.findById(image).orElseThrow().getOwner();
    }
}
