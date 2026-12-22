/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OwnRolesView;
import de.paladinsinn.torg.dcis.web.model.UserProfileDetailView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.Mockito.mock;

/**
 * The role forms of the profile page (ADR-056): the role check boxes of another profile show only the roles that the
 * viewer may set, and the own profile shows the self-service and the resignations. All profiles are synthetic.
 */
class UserProfileRoleFormsTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private final MessageLocalizer t = TestLocalizer.create();
    private final UserProfileViewMapper mapper = new UserProfileViewMapper(t, mock(HistoryQuery.class));
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn-viewer", null, "/ctx/user-profile", List.of());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static UserProfile profile(final String subject, final UserRole... roles) {
        return UserProfile.newFor(ISSUER, subject, "syn-" + subject, "SYN " + subject, null, Set.of(roles),
                Clock.systemUTC()).toBuilder().version(4).id(UUID.fromString("90000000-0000-4000-8000-0000000000d1"))
                .build();
    }

    private UserProfileDetailView detail(final UserProfile profile, final OperativeCaller caller) {
        return mapper.detail(frame, profile, List.of(), caller, null, null, null, null, List.of());
    }

    @Test
    void anAdminSeesEveryRoleAndNoSelfService() {
        OperativeCaller admin = new OperativeCaller("syn-admin", Set.of("ADMIN"), ISSUER, "admin", null);

        UserProfileDetailView other = detail(profile("other", UserRole.HANDLER, UserRole.JUDGE), admin);
        UserProfileDetailView own = detail(profile("admin", UserRole.ADMIN), admin);

        assertThat(other.roleChoices()).extracting(Option::value)
                .containsExactly("HANDLER", "COMMANDER", "ORGA", "JUDGE", "ADMIN");
        assertThat(other.roleChoices()).filteredOn(Option::selected).extracting(Option::value)
                .containsExactly("HANDLER", "JUDGE");
        assertThat(other.ownRoles()).isNull();
        assertThat(own.roleChoices()).hasSize(UserRole.values().length);
        assertThat(own.ownRoles()).isNull();
    }

    @Test
    void anOrgaSeesOnlyTheJudgeBoxOfAnotherProfile() {
        OperativeCaller orga = new OperativeCaller("syn-orga", Set.of("HANDLER", "ORGA"), ISSUER, "orga", null);
        OperativeCaller judge = new OperativeCaller("syn-judge", Set.of("HANDLER", "JUDGE"), ISSUER, "judge", null);

        assertThat(detail(profile("other"), orga).roleChoices()).extracting(Option::value).containsExactly("JUDGE");
        assertThat(detail(profile("other"), judge).roleChoices()).isEmpty();
    }

    @Test
    void theOwnerSeesTheSelfServiceAndTheResignations() {
        OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("HANDLER", "JUDGE", "ORGA"), ISSUER, "owner",
                null);

        UserProfileDetailView own = detail(profile("owner", UserRole.HANDLER, UserRole.JUDGE, UserRole.ORGA), owner);

        assertThat(own.roleChoices()).isEmpty();
        OwnRolesView roles = own.ownRoles();
        assertThat(roles.action()).isEqualTo("/ctx/user-profile/90000000-0000-4000-8000-0000000000d1/own-roles");
        assertThat(roles.roles()).extracting(Option::value, Option::selected)
                .containsExactly(tuple("HANDLER", true),
                        tuple("COMMANDER", false));
        assertThat(roles.resignation()).extracting(OwnRolesView.Resignation::role, OwnRolesView.Resignation::modalId)
                .containsExactlyInAnyOrder(tuple("ORGA", "up-resign-orga"),
                        tuple("JUDGE", "up-resign-judge"));
        assertThat(roles.resignation()).extracting(OwnRolesView.Resignation::action).contains(
                "/ctx/user-profile/90000000-0000-4000-8000-0000000000d1/resign?role=JUDGE&version=4");
    }

    @Test
    void anOwnerWithoutJudgeOrOrgaResignsNothing() {
        OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("HANDLER"), ISSUER, "owner", null);

        assertThat(detail(profile("owner", UserRole.COMMANDER), owner).ownRoles().resignation()).isEmpty();
    }
}
