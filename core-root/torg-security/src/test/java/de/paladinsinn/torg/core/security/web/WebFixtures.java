/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.AttributeAccess;
import de.paladinsinn.torg.core.security.domain.AttributeType;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.mockito.Mockito;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;

import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;

/** Synthetic fixtures of the tests of the shared profile pages. */
final class WebFixtures {
    static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    static final String ISSUER = "https://sso.example.test/realms/synthetic";
    static final String EDITOR = "editors/SYN1";
    static final UUID OWNER_ID = UUID.fromString("0a000000-0000-4000-8000-000000000001");
    static final UUID OTHER_ID = UUID.fromString("0a000000-0000-4000-8000-000000000002");
    static final UUID ADMIN_ID = UUID.fromString("0a000000-0000-4000-8000-000000000003");
    static final UUID CHIEF_ID = UUID.fromString("0a000000-0000-4000-8000-000000000004");
    static final UUID KEY_ID = UUID.fromString("0b000000-0000-4000-8000-000000000001");
    static final UserProfileTexts EN = UserProfileTexts.forLocale(Locale.ENGLISH);

    private WebFixtures() {
    }

    static RoleCatalogue catalogue() {
        return Fixtures.catalogue();
    }

    static ProfileAccess access(final boolean leanList) {
        return leanList ? new ProfileAccess(Fixtures.policy(Fixtures.CHIEF)) : new ProfileAccess(Fixtures.policy());
    }

    static UserProfilePolicy profilePolicy() {
        return new UserProfilePolicy(new ProfileExtensions(List.of(
                new ProfileAttributeDefinition("pronouns", AttributeType.STRING, List.of(), null, false, false, 40,
                        AttributeAccess.OWNER, AttributeAccess.OWNER),
                new ProfileAttributeDefinition("tier", AttributeType.ENUM, List.of("bronze", "gold"), null, true,
                        false, 20, AttributeAccess.ADMIN, AttributeAccess.ADMIN))));
    }

    static ApiKeyLifetime lifetime() {
        return new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of(Fixtures.ADMIN));
    }

    static UserProfileWebSettings settings() {
        return new UserProfileWebSettings("/user-profile", "app/userProfilePage", "/admin/oauth2/authorization/sso",
                "X-API-Key", "/link", 20);
    }

    static UserTime time() {
        TorgI18nProperties properties = new TorgI18nProperties();
        return new UserTime(request -> BERLIN, properties, CLOCK).withZone(BERLIN, Locale.ENGLISH);
    }

    static ProfileExtension extension() {
        return new ProfileExtension() {
            @Override
            public List<Violation> violationsOf(final UserProfile profile, final ProfileAttributeDefinition definition,
                                                final String value) {
                return List.of();
            }

            @Override
            public List<ProfilePageFragment> fragments() {
                return List.of(new ProfilePageFragment("factions", "app/profileFactions", "app.tab.factions"));
            }
        };
    }

    static StaticMessageSource messages() {
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("app.tab.factions", Locale.ENGLISH, "Factions");
        return messages;
    }

    static UserProfileViews views(final boolean leanList) {
        return new UserProfileViews(access(leanList), lifetime(), settings(), time(), List.of(extension()), CLOCK,
                messages());
    }

    /**
     * Lets the mocked query answer the attributes of the profile extensions like the use case does with the
     * {@link #profilePolicy()}: the visible attributes of a profile and the attributes that the caller edits.
     *
     * @param query    the mocked query.
     * @param leanList whether the role policy has the lean profile list.
     */
    static void answerAttributes(final UserProfileQuery query, final boolean leanList) {
        ProfileAccess access = access(leanList);
        ProfileExtensions extensions = profilePolicy().extensions();
        // doAnswer: a second call replaces the answers without running the first ones.
        Mockito.lenient().doAnswer(invocation -> {
            UserProfile profile = invocation.getArgument(0);
            SecurityCaller caller = invocation.getArgument(1);
            return extensions.visible(profile.getAttributes(), access.owns(caller, profile), access.isAdmin(caller));
        }).when(query).visibleAttributes(any(), any());
        Mockito.lenient().doAnswer(invocation -> {
            UUID id = invocation.getArgument(0);
            SecurityCaller caller = invocation.getArgument(1);
            return extensions.definitions().stream()
                    .filter(definition -> definition.editableBy(id.equals(caller.profileId()),
                            access.isAdmin(caller)))
                    .toList();
        }).when(query).editableAttributes(any(), any());
    }

    static UserProfile profile(final UUID id, final String subject, final String... roles) {
        return UserProfile.builder().id(id).version(3L).created(NOW.minusSeconds(86_400)).modified(NOW)
                .issuer(ISSUER).subject(subject).userName("user-" + subject).name("Name " + subject)
                .email(subject + "@example.test").timeZone("Europe/Berlin").publiclyVisible(true)
                .roles(Set.of(roles)).attributes(Map.of("pronouns", "they", "tier", "gold")).build();
    }

    static UserProfile owner(final String... roles) {
        return profile(OWNER_ID, "owner", roles);
    }

    static UserProfile other(final String... roles) {
        return profile(OTHER_ID, "other", roles);
    }

    static ApiKey key(final Set<String> roles, final int rateLimit, final Instant lastUsed, final Instant expires) {
        return ApiKey.builder().id(KEY_ID).version(1L).created(NOW.minusSeconds(3_600)).modified(NOW)
                .ownerProfileId(OWNER_ID).prefix("torg_abc123").secretHash("0".repeat(64)).digestKeyId("k1")
                .description("Synthetic script").roles(roles).expires(expires).lastUsed(lastUsed)
                .rateLimit(rateLimit).build();
    }

    /**
     * @param profileId the profile of the caller.
     * @param subject   the subject of the caller.
     * @param roles     the roles of the role catalogue.
     * @return a signed-in user with the claims, the profile authority, and the role authorities.
     */
    static Authentication user(final UUID profileId, final String subject, final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new UserProfileAuthority(profileId));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(catalogue().authorityOf(role)));
        }
        Jwt jwt = Jwt.withTokenValue("synthetic").header("alg", "none").claim("iss", ISSUER).claim("sub", subject)
                .build();
        return new TestingAuthenticationToken(jwt, "n/a", authorities);
    }

    static Authentication ownerUser(final String... roles) {
        return user(OWNER_ID, "owner", roles);
    }

    static Authentication admin() {
        return user(ADMIN_ID, "admin", Fixtures.ADMIN);
    }

    static Authentication chief() {
        return user(CHIEF_ID, "chief", Fixtures.CHIEF);
    }
}
