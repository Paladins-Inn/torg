/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.UserProfileAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;

/**
 * Synthetic users with a user profile for the integration tests (ADR-056): ownership follows the id of the user
 * profile, so a signed-in test user needs a stored profile, and its web session carries the
 * {@link UserProfileAuthority} of that profile like a real login.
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
        UUID id = login.signIn(new LoginIdentity(ISSUER, subject, userName, userName, null, Set.of(roles)))
                .profileId();
        return new TestUser(userName, subject, id);
    }

    /**
     * Makes the profile of the user publicly visible, as its owner, so that every reader may see it (ADR-056).
     *
     * @param query   the queries of the user profiles.
     * @param command the changes of the user profiles.
     * @param user    the user.
     */
    public static void publish(final UserProfileQuery query, final UserProfileCommand command, final TestUser user) {
        OperativeCaller owner = user.caller();
        UserProfile profile = query.findOwn(owner).orElseThrow();
        command.update(profile.getId(), new UserProfileChanges(profile.getVersion(), profile.getName(), true,
                profile.getBlacklist() == null ? Set.of() : profile.getBlacklist()), null, owner);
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
            known.put("test-player-a", new TestUser("test-player-a", "a0000000-0000-4000-8000-000000000001", PLAYER_A));
            known.put("test-player-b", new TestUser("test-player-b", "a0000000-0000-4000-8000-000000000002", PLAYER_B));
            known.put("test-commander", new TestUser("test-commander", "a0000000-0000-4000-8000-000000000003",
                    COMMANDER));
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
     */
    public record TestUser(String userName, String subject, UUID profileId) {
        /**
         * @param roles the roles without {@code ROLE_} prefix.
         * @return the caller of a use case.
         */
        public OperativeCaller caller(final String... roles) {
            return new OperativeCaller(userName, Set.of(roles), ISSUER, subject, profileId);
        }

        /**
         * @param roles the roles without {@code ROLE_} prefix.
         * @return the web login with the roles and the profile of the user, like the login mapper sets them.
         */
        public RequestPostProcessor login(final String... roles) {
            List<GrantedAuthority> authorities = new ArrayList<>(Arrays.stream(roles)
                    .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
            authorities.add(new UserProfileAuthority(profileId));
            // The principal name is the user name, like the login with the registration of the DCIS (ADR-056).
            OidcIdToken token = OidcIdToken.withTokenValue("id-token").subject(subject).issuer(ISSUER)
                    .claim("preferred_username", userName).build();
            return oidcLogin().oidcUser(new DefaultOidcUser(authorities, token, "preferred_username"));
        }
    }
}
