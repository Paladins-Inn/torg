/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

/**
 * Synthetic users with a shared user profile of torg-security for the integration tests (ADR-056, ADR-064): ownership
 * follows the id of the user profile, so a signed-in test user needs a stored profile, and its web session carries the
 * {@link UserProfileAuthority} of that profile like a real login. The roles are the DCIS role names in upper case, as
 * the authorities carry them; the login of torg-security takes the names of the role groups in lower case.
 */
public final class TestUserProfiles {
    /** The invented issuer of the synthetic identities. */
    public static final String ISSUER = "https://sso.example.test/realms/synthetic";
    /** The profile {@code test-player-a} of the synthetic test data; owns two operatives, publicly visible. */
    public static final UUID PLAYER_A = UUID.fromString("90000000-0000-4000-8000-000000000001");
    /** The profile {@code test-player-b} of the synthetic test data; owns two operatives, not publicly visible. */
    public static final UUID PLAYER_B = UUID.fromString("90000000-0000-4000-8000-000000000002");
    /** The profile {@code test-commander} of the synthetic test data; commands the briefing and the report. */
    public static final UUID COMMANDER = UUID.fromString("90000000-0000-4000-8000-000000000003");

    private TestUserProfiles() {
    }

    /**
     * Signs the synthetic user in once, so the profile exists.
     *
     * @param login    the use case of the sign-in.
     * @param userName the user name; unique per test run.
     * @param roles    the roles of the token without {@code ROLE_} prefix.
     * @return the user with the id of the profile.
     */
    public static TestUser signIn(final UserProfileLogin login, final String userName, final String... roles) {
        String subject = "sub-" + userName;
        // The name of the profile is the user name, so the pages show the user name where they show the profile.
        Set<String> groups = Arrays.stream(roles).map(role -> role.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        SignedIn signedIn = login.signIn(new LoginIdentity(ISSUER, subject, userName, userName, null, groups, null));
        return new TestUser(userName, subject, signedIn.profileId(),
                rolesAtLogin(login, userName, subject, signedIn.roles()));
    }

    /**
     * A login stores its roles in the profile, and the session counts only the roles that the profile holds (ADR-064).
     *
     * @param login    the use case of the sign-in.
     * @param userName the user name.
     * @param subject  the OIDC subject.
     * @param roles    the roles that the profile holds, in lower case.
     * @return adds the roles of a login to the roles of the profile.
     */
    private static Consumer<Set<String>> rolesAtLogin(final UserProfileLogin login, final String userName,
                                                      final String subject, final Set<String> roles) {
        Set<String> held = new HashSet<>(roles);
        return added -> {
            if (held.addAll(added)) {
                login.signIn(new LoginIdentity(ISSUER, subject, userName, userName, null, Set.copyOf(held), null));
            }
        };
    }

    /**
     * Makes the profile of the user publicly visible, as its owner, so that every reader may see it (ADR-056).
     *
     * @param query   the queries of the shared user profiles.
     * @param command the changes of the shared user profiles.
     * @param user    the user.
     */
    public static void publish(final UserProfileQuery query, final UserProfileCommand command, final TestUser user) {
        SecurityCaller owner = user.securityCaller();
        UserProfile profile = query.findOwn(owner).orElseThrow();
        command.update(profile.getId(), new UserProfileChanges(profile.getVersion(), profile.getName(), true,
                profile.getTimeZone(), null), owner);
    }

    /**
     * The users of one test class: the three profiles of the synthetic test data by their user names, and a profile
     * signed in once for every other user name.
     */
    public static final class Users {
        private final UserProfileLogin login;
        private final Map<String, TestUser> known = new HashMap<>();

        /**
         * @param login the use case of the sign-in.
         */
        public Users(final UserProfileLogin login) {
            this.login = login;
            known("test-player-a", "a0000000-0000-4000-8000-000000000001", PLAYER_A, Set.of("handler"));
            known("test-player-b", "a0000000-0000-4000-8000-000000000002", PLAYER_B, Set.of("handler"));
            known("test-commander", "a0000000-0000-4000-8000-000000000003", COMMANDER, Set.of("handler", "commander"));
        }

        private void known(final String userName, final String subject, final UUID id, final Set<String> roles) {
            known.put(userName, new TestUser(userName, subject, id, rolesAtLogin(login, userName, subject, roles)));
        }

        /**
         * @param userName the user name.
         * @return the user with a stored profile.
         */
        public TestUser get(final String userName) {
            return known.computeIfAbsent(userName, name -> signIn(login, name));
        }

        /**
         * Signs the user in with the roles, so that the profile has them, for example {@code COMMANDER} for the
         * commander filter.
         *
         * @param userName the user name.
         * @param roles    the roles of the token without {@code ROLE_} prefix.
         * @return the user with a stored profile.
         */
        public TestUser withRoles(final String userName, final String... roles) {
            TestUser user = signIn(login, userName, roles);
            known.put(userName, user);
            return user;
        }
    }

    /**
     * A synthetic user with a stored user profile.
     *
     * @param userName  the user name.
     * @param subject   the OIDC subject.
     * @param profileId the id of the user profile.
     * @param stored    stores the roles of a login in the user profile.
     */
    public record TestUser(String userName, String subject, UUID profileId, Consumer<Set<String>> stored) {
        private static final Set<String> ROLES = Set.of("handler", "commander", "orga", "judge", "admin");

        /**
         * @param roles the roles without {@code ROLE_} prefix.
         * @return the caller of a use case.
         */
        public OperativeCaller caller(final String... roles) {
            return new OperativeCaller(userName, Set.of(roles), ISSUER, subject, profileId);
        }

        /**
         * @param roles the names of the role groups in lower case, for example {@code judge}.
         * @return the caller of a use case of torg-security.
         */
        public SecurityCaller securityCaller(final String... roles) {
            return new SecurityCaller(profileId, ISSUER, subject, Set.of(roles));
        }

        /**
         * @param roles the roles without {@code ROLE_} prefix.
         * @return the web login with the roles and the profile of the user, like the login mapper sets them.
         */
        public RequestPostProcessor login(final String... roles) {
            stored.accept(Arrays.stream(roles).map(role -> role.toLowerCase(Locale.ROOT)).filter(ROLES::contains)
                    .collect(Collectors.toSet()));
            List<GrantedAuthority> authorities = new ArrayList<>(Arrays.stream(roles)
                    .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
            authorities.add(new UserProfileAuthority(profileId));
            // The principal name is the user name, like the login with the registration of the DCIS (ADR-056).
            OidcIdToken token = OidcIdToken.withTokenValue("id-token").subject(subject).issuer(ISSUER)
                    .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600))
                    .claim("preferred_username", userName).build();
            return oidcLogin().oidcUser(new DefaultOidcUser(authorities, token, "preferred_username"));
        }
    }
}
