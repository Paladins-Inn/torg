/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.UserProfileFormInput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The time zone of a user profile in the web UI and the REST API (ADR-044, ADR-056): the searchable select of the
 * edit form, the label on the detail page for the managers of the profile, the change, and the API fields.
 */
class UserProfileTimeZoneTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);

    private final MessageLocalizer t = TestLocalizer.create();
    private final UserTime time = new UserTime(r -> ZoneId.of("UTC"), new TorgI18nProperties(), CLOCK)
            .withZone(ZoneId.of("UTC"), Locale.UK);
    private final UserProfileViewMapper mapper = new UserProfileViewMapper(t, mock(HistoryQuery.class), time);
    private final UserProfile profile = UserProfile.newFor(ISSUER, "sub-owner", "syn-owner", "SYN Owner", null,
            Set.of(UserRole.HANDLER), "Asia/Tokyo", CLOCK).toBuilder().version(1).build();
    private final OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("HANDLER"), ISSUER, "sub-owner",
            profile.getId());
    private final OperativeCaller stranger = new OperativeCaller("syn-other", Set.of("HANDLER"), ISSUER, "sub-other",
            null);
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn-owner", null, "/ctx/user-profile", List.of());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static String selected(final List<Option> options) {
        return options.stream().filter(Option::selected).map(Option::value).findFirst().orElse(null);
    }

    @Test
    void theEditFormOffersEveryZoneWithTheZoneOfTheProfileSelected() {
        var form = mapper.form(frame, profile, List.of(), null, List.of());

        assertThat(selected(form.zones())).isEqualTo("Asia/Tokyo");
        assertThat(form.zones()).hasSizeGreaterThan(20).extracting(Option::value).contains("UTC", "Europe/Berlin");
    }

    @Test
    void aRefusedFormKeepsTheSubmittedZoneAndAFormWithoutZoneTheStoredOne() {
        var submitted = mapper.form(frame, profile, List.of(), new UserProfileFormInput(1, "SYN Owner", false, null,
                null, "Europe/Berlin"), List.of("error"));
        var older = mapper.form(frame, profile, List.of(), new UserProfileFormInput(1, "SYN Owner", false, null,
                null), List.of());

        assertThat(selected(submitted.zones())).isEqualTo("Europe/Berlin");
        assertThat(selected(older.zones())).isEqualTo("Asia/Tokyo");
    }

    @Test
    void theManagersOfTheProfileSeeItsZoneWithTheOffsetAndOthersDoNot() {
        var own = mapper.detail(frame, profile, List.of(), owner, null, null, null, null, List.of());
        var other = mapper.detail(frame, profile.toBuilder().publiclyVisible(true).build(), List.of(), stranger,
                null, null, null, null, List.of());
        var unknown = mapper.detail(frame, profile.toBuilder().timeZone("Mars/Base").build(), List.of(), owner, null,
                null, null, null, List.of());

        assertThat(own.timeZone()).startsWith("Asia/Tokyo – ").endsWith("(UTC+09:00)");
        assertThat(other.timeZone()).isNull();
        assertThat(unknown.timeZone()).isEqualTo("Mars/Base");
    }

    @Test
    void theOlderConstructorUsesTheConfiguredZone() {
        var older = new UserProfileViewMapper(t, mock(HistoryQuery.class));

        assertThat(selected(older.form(frame, profile, List.of(), null, List.of()).zones())).isEqualTo("Asia/Tokyo");
    }

    @Test
    void theEditOfTheProfileHandsTheChosenZoneToTheUseCase() {
        UserProfileQuery query = mock(UserProfileQuery.class);
        UserProfileCommand command = mock(UserProfileCommand.class);
        when(query.get(eq(profile.getId()), any())).thenReturn(profile);
        UserProfilePagesController controller = new UserProfilePagesController(query, command,
                new OperativeCallerFactory(), mock(FactionSelection.class), mock(DcisViewMapper.class),
                mock(UserProfileViewMapper.class), mock(FactionQuery.class), mock(FactionViewMapper.class));
        var authentication = new TestingAuthenticationToken("syn-owner", "n/a", "ROLE_HANDLER");
        MockHttpServletRequest request = new MockHttpServletRequest();

        controller.edit(profile.getId(), new UserProfileFormInput(1, "SYN Owner", null, null, null, "Europe/Berlin"),
                authentication, request, new MockHttpServletResponse(), new ExtendedModelMap());
        controller.edit(profile.getId(), new UserProfileFormInput(1, "SYN Owner", null, null, null, " "),
                authentication, request, new MockHttpServletResponse(), new ExtendedModelMap());

        ArgumentCaptor<UserProfileChanges> changes = ArgumentCaptor.forClass(UserProfileChanges.class);
        verify(command, org.mockito.Mockito.times(2)).update(eq(profile.getId()), changes.capture(), any(), any());
        assertThat(changes.getAllValues()).extracting(UserProfileChanges::timeZone)
                .containsExactly("Europe/Berlin", null);
    }
}
