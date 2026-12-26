/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.core.security.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyFormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeysView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.time.Period;
import java.util.List;
import java.util.Set;

import static de.paladinsinn.torg.core.security.web.WebFixtures.KEY_ID;
import static de.paladinsinn.torg.core.security.web.WebFixtures.NOW;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** The API keys of the shared profile pages with mocked use cases (ADR-061, ADR-064). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // the profile and the lifetime are stubbed for every test
class UserProfileApiKeyPagesControllerTest {
    private static final String KEYS = "/user-profile/" + OWNER_ID + "/api-keys";
    private static final Instant EXPIRES = Instant.parse("2027-06-30T21:59:59Z");

    @Mock
    private ApiKeyQuery query;
    @Mock
    private ApiKeyCommand command;
    @Mock
    private UserProfileQuery profiles;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var controller = new UserProfileApiKeyPagesController(query, command, profiles, WebFixtures.access(true),
                new SecurityCallerFactory(WebFixtures.catalogue()), WebFixtures.views(true), WebFixtures.settings(),
                WebFixtures.time());
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new UserProfilePagesExceptionHandler(WebFixtures.settings())).build();
        when(profiles.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner(Fixtures.ADMIN, Fixtures.CHIEF));
        when(query.lifetime()).thenReturn(WebFixtures.lifetime());
    }

    private static UserProfilePage page(final MvcResult result) {
        assertThat(result.getModelAndView().getViewName()).isEqualTo("app/userProfilePage");
        return (UserProfilePage) result.getModelAndView().getModel().get(UserProfilePage.MODEL);
    }

    @Test
    void theTabListsTheKeysOfTheOwner() throws Exception {
        when(query.list(eq(OWNER_ID), any())).thenReturn(List.of(
                WebFixtures.key(Set.of(Fixtures.CHIEF), 60, NOW.minusSeconds(60), EXPIRES),
                WebFixtures.key(Set.of(), ApiKey.UNLIMITED, null, NOW.minusSeconds(1))));

        var result = mvc.perform(get(KEYS).principal(WebFixtures.ownerUser(Fixtures.ADMIN))).andReturn();

        assertThat(result.getModelAndView().getViewName()).isEqualTo("torg/user-profile/apiKeys");
        ApiKeysView view = (ApiKeysView) result.getModelAndView().getModel().get("view");
        assertThat(view.newUrl()).isEqualTo(KEYS + "/new");
        assertThat(view.rows()).extracting(UserProfileViewModels.ApiKeyRow::rateLimit)
                .containsExactly("60 per minute", "No limit");
        assertThat(view.rows()).extracting(UserProfileViewModels.ApiKeyRow::expired).containsExactly(false, true);
        assertThat(view.rows()).extracting(UserProfileViewModels.ApiKeyRow::roles)
                .containsExactly("Chief editor", "No role");
        assertThat(view.rows().get(1).lastUsed()).isEmpty();
        assertThat(view.rows().getFirst().revokeUrl()).isEqualTo(KEYS + "/" + KEY_ID + "/delete");
    }

    @Test
    void theAdminSeesNoLinkToANewKey() throws Exception {
        when(query.list(eq(OWNER_ID), any())).thenReturn(List.of());

        var result = mvc.perform(get(KEYS).principal(WebFixtures.admin())).andReturn();

        assertThat(((ApiKeysView) result.getModelAndView().getModel().get("view")).newUrl()).isNull();
    }

    @Test
    void theFormOfANewKeyPreselectsOnlyTheUnprivilegedRoles() throws Exception {

        var page = page(mvc.perform(get(KEYS + "/new").principal(WebFixtures.ownerUser(Fixtures.ADMIN))).andReturn());

        assertThat(page.kind()).isEqualTo(UserProfilePage.Kind.API_KEY_FORM);
        assertThat(page.title()).isEqualTo("New API key");
        ApiKeyFormView view = page.apiKeyForm();
        assertThat(view.isNew()).isTrue();
        assertThat(view.editsDetails()).isTrue();
        assertThat(view.limitsRate()).isFalse();
        assertThat(view.roles()).extracting(UserProfileViewModels.ApiKeyRole::value, UserProfileViewModels.ApiKeyRole::checked,
                UserProfileViewModels.ApiKeyRole::privileged)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(Fixtures.ADMIN, false, true),
                        org.assertj.core.groups.Tuple.tuple(Fixtures.CHIEF, true, false));
        assertThat(view.expires()).isEqualTo("2028-12-23");
        assertThat(view.minDate()).isEqualTo("2026-12-24");
        assertThat(view.maxDate()).isEqualTo("2028-12-23");
        assertThat(view.expiresHint()).contains("Europe/Berlin");
        assertThat(view.action()).isEqualTo(KEYS);
        assertThat(view.cancelUrl()).isEqualTo("/user-profile/" + OWNER_ID + "?tab=api-keys");
    }

    @Test
    void onlyTheOwnerOpensTheFormOfANewKey() throws Exception {
        var result = mvc.perform(get(KEYS + "/new").principal(WebFixtures.admin())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void creatingAKeyShowsItOnce() throws Exception {
        ApiKey key = WebFixtures.key(Set.of(Fixtures.CHIEF), ApiKey.UNLIMITED, null, EXPIRES);
        when(command.create(eq(OWNER_ID), any(), any())).thenReturn(new IssuedApiKey(key, "torg_abc123.secret"));

        var result = mvc.perform(post(KEYS).param("description", "Script").param("roles", Fixtures.CHIEF)
                .param("expires", "2027-06-30").principal(WebFixtures.ownerUser(Fixtures.ADMIN))).andReturn();

        assertThat(result.getResponse().getHeader("Cache-Control")).isEqualTo("no-store");
        var page = page(result);
        assertThat(page.kind()).isEqualTo(UserProfilePage.Kind.API_KEY_CREATED);
        assertThat(page.apiKeyCreated().secret()).isEqualTo("torg_abc123.secret");
        assertThat(page.apiKeyCreated().header()).isEqualTo("X-API-Key");
        assertThat(page.apiKeyCreated().toString()).doesNotContain("secret=torg");
        var details = ArgumentCaptor.forClass(ApiKeyDetails.class);
        verify(command).create(eq(OWNER_ID), details.capture(), any());
        assertThat(details.getValue().expires()).isEqualTo(EXPIRES);
        assertThat(details.getValue().roles()).containsExactly(Fixtures.CHIEF);
    }

    @Test
    void anInvalidDateIsRejectedBeforeTheUseCase() throws Exception {

        var result = mvc.perform(post(KEYS).param("description", "Script").param("expires", "tomorrow")
                .principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        ApiKeyFormView view = page(result).apiKeyForm();
        assertThat(view.expiresInvalid()).isTrue();
        assertThat(view.errors()).containsExactly("The expiry is not a valid date.");
        verify(command, never()).create(any(), any(), any());
    }

    @Test
    void theViolationsOfTheUseCaseAreShownAtTheirFields() throws Exception {
        when(query.lifetime()).thenReturn(WebFixtures.lifetime());
        when(command.create(eq(OWNER_ID), any(), any())).thenThrow(new InvalidApiKeyException(List.of(
                Violation.of("expires", Violation.REQUIRED),
                Violation.of("expires", Violation.EXPIRY_TOO_LATE, Period.ofMonths(3)),
                Violation.of("roles", Violation.ROLE_NOT_HELD, "admin"),
                Violation.of("description", Violation.REQUIRED))));

        var result = mvc.perform(post(KEYS).principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        ApiKeyFormView view = page(result).apiKeyForm();
        assertThat(view.expiresInvalid()).isTrue();
        assertThat(view.rolesInvalid()).isTrue();
        assertThat(view.descriptionInvalid()).isTrue();
        assertThat(view.rateLimitInvalid()).isFalse();
        assertThat(view.errors()).contains("Expires is required.", "Roles: the role admin is not held.");
        assertThat(view.errors().get(1)).startsWith("Expires is too late: a key may live at most 3");
        var details = ArgumentCaptor.forClass(ApiKeyDetails.class);
        verify(command).create(eq(OWNER_ID), details.capture(), any());
        assertThat(details.getValue().expires()).isNull();
    }

    @Test
    void theOwnerEditsTheDetailsOfAKey() throws Exception {
        when(query.get(eq(OWNER_ID), eq(KEY_ID), any())).thenReturn(WebFixtures.key(Set.of(Fixtures.CHIEF,
                "editors/LOST"), 10, null, EXPIRES));

        var page = page(mvc.perform(get(KEYS + "/" + KEY_ID + "/edit").principal(WebFixtures.ownerUser()))
                .andReturn());

        ApiKeyFormView view = page.apiKeyForm();
        assertThat(page.title()).isEqualTo("Edit API key torg_abc123");
        assertThat(view.isNew()).isFalse();
        assertThat(view.editsDetails()).isTrue();
        assertThat(view.limitsRate()).isFalse();
        assertThat(view.expires()).isEqualTo("2027-06-30");
        assertThat(view.rateLimit()).isEqualTo("10");
        assertThat(view.roles()).filteredOn(UserProfileViewModels.ApiKeyRole::checked)
                .extracting(UserProfileViewModels.ApiKeyRole::value).containsExactly(Fixtures.CHIEF);
        assertThat(view.action()).isEqualTo(KEYS + "/" + KEY_ID);
    }

    @Test
    void theAdminChangesOnlyTheRateLimit() throws Exception {
        when(query.get(eq(OWNER_ID), eq(KEY_ID), any())).thenReturn(WebFixtures.key(Set.of(), 10, null, EXPIRES));

        var result = mvc.perform(post(KEYS + "/" + KEY_ID).param("rateLimit", " 120 ")
                .principal(WebFixtures.admin())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(303);
        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/user-profile/" + OWNER_ID + "?tab=api-keys");
        var change = ArgumentCaptor.forClass(ApiKeyChange.class);
        verify(command).update(eq(OWNER_ID), eq(KEY_ID), change.capture(), any());
        assertThat(change.getValue()).isEqualTo(new ApiKeyChange(null, 120));
    }

    @Test
    void theAdminEditFormOffersTheRateLimit() throws Exception {
        when(query.get(eq(OWNER_ID), eq(KEY_ID), any())).thenReturn(WebFixtures.key(Set.of(), 10, null, EXPIRES));

        ApiKeyFormView view = page(mvc.perform(get(KEYS + "/" + KEY_ID + "/edit").principal(WebFixtures.admin()))
                .andReturn()).apiKeyForm();

        assertThat(view.editsDetails()).isFalse();
        assertThat(view.limitsRate()).isTrue();
        assertThat(view.keyRoles()).isEqualTo("No role");
    }

    @Test
    void anInvalidRateLimitIsRejected() throws Exception {
        when(query.get(eq(OWNER_ID), eq(KEY_ID), any())).thenReturn(WebFixtures.key(Set.of(), 10, null, EXPIRES));

        var result = mvc.perform(post(KEYS + "/" + KEY_ID).param("rateLimit", "many")
                .principal(WebFixtures.admin())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        ApiKeyFormView view = page(result).apiKeyForm();
        assertThat(view.rateLimitInvalid()).isTrue();
        assertThat(view.errors()).containsExactly("Rate limit must be -1 or between 1 and 100,000.");
    }

    @Test
    void theOwnerChangesTheDetailsAndTheUseCaseMayRefuseThem() throws Exception {
        when(query.get(eq(OWNER_ID), eq(KEY_ID), any())).thenReturn(WebFixtures.key(Set.of(), 10, null, EXPIRES));
        when(command.update(eq(OWNER_ID), eq(KEY_ID), any(), any())).thenThrow(new InvalidApiKeyException(List.of(
                Violation.of("expires", Violation.EXPIRY_PAST))));

        var result = mvc.perform(post(KEYS + "/" + KEY_ID).param("description", "New").param("roles", Fixtures.CHIEF)
                .param("expires", "2027-01-31").principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        assertThat(page(result).apiKeyForm().errors()).containsExactly("Expires must be in the future.");
        var change = ArgumentCaptor.forClass(ApiKeyChange.class);
        verify(command).update(eq(OWNER_ID), eq(KEY_ID), change.capture(), any());
        assertThat(change.getValue().rateLimit()).isNull();
        assertThat(change.getValue().details().description()).isEqualTo("New");
        assertThat(change.getValue().details().expires()).isEqualTo(Instant.parse("2027-01-31T22:59:59Z"));
    }

    @Test
    void revokingAKeyLeadsBackToTheTab() throws Exception {
        var result = mvc.perform(post(KEYS + "/" + KEY_ID + "/delete").principal(WebFixtures.ownerUser()))
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/user-profile/" + OWNER_ID + "?tab=api-keys");
        verify(command).revoke(eq(OWNER_ID), eq(KEY_ID), any());
    }

    @Test
    void anUnknownKeyAnswersNotFound() throws Exception {
        when(query.get(eq(OWNER_ID), eq(KEY_ID), any())).thenThrow(new ApiKeyNotFoundException(KEY_ID));

        var result = mvc.perform(get(KEYS + "/" + KEY_ID + "/edit").principal(WebFixtures.ownerUser())).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
    }
}
