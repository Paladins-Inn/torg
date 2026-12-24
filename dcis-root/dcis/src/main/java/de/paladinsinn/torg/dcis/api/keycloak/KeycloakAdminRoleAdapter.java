/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.keycloak;

import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The roles of a user at Keycloak through the Keycloak Admin REST API (ADR-056). A role is the group of the same name
 * in lower case at its exact path ({@link KeycloakGroupAuthoritiesMapper#rolePath(String, UserRole)}); other groups of
 * the user stay untouched. The Keycloak user id is the OpenID Connect subject.
 *
 * <p>The adapter signs in with the client credentials of a service account (roles {@code view-users},
 * {@code manage-users}, and {@code query-groups} of {@code realm-management}) and keeps the access token until shortly
 * before it expires. Every failure of Keycloak becomes an {@link IdentityProviderUnavailableException}; a change of
 * several groups that fails half-way sets back the calls it made before. Logs carry no subject and no user name.</p>
 */
@Slf4j
public class KeycloakAdminRoleAdapter implements IdentityProviderRolePort {
    /** The token is renewed this many seconds before it expires. */
    static final long TOKEN_MARGIN_SECONDS = 30;
    private static final ParameterizedTypeReference<List<Map<String, Object>>> GROUPS =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<Map<String, Object>> OBJECT =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient client;
    private final String tokenUri;
    private final String adminBase;
    private final String clientId;
    private final String clientSecret;
    private final String roleGroupParent;
    private final Clock clock;

    private String accessToken;
    private Instant accessTokenExpiry = Instant.MIN;

    /**
     * @param client          the HTTP client, with its timeouts.
     * @param issuer          the issuer of the realm, for example {@code https://sso.example.org/realms/syn}.
     * @param clientId        the client id of the service account.
     * @param clientSecret    the client secret of the service account.
     * @param roleGroupParent the parent group of the role groups; {@code null} or blank for top-level groups.
     * @param clock           the clock of the token expiry.
     */
    // Explicit constructor: it derives the token and admin URIs from the issuer and validates them.
    public KeycloakAdminRoleAdapter(
            final RestClient client, final String issuer, final String clientId, final String clientSecret,
            final String roleGroupParent, final Clock clock) {
        this.client = Objects.requireNonNull(client, "client");
        String realm = Objects.requireNonNull(issuer, "issuer").replaceAll("/+$", "");
        int index = realm.lastIndexOf("/realms/");
        if (index < 0) {
            throw new IllegalArgumentException("The issuer is no Keycloak realm URL.");
        }
        this.tokenUri = realm + "/protocol/openid-connect/token";
        this.adminBase = realm.substring(0, index) + "/admin" + realm.substring(index);
        this.clientId = Objects.requireNonNull(clientId, "clientId");
        this.clientSecret = Objects.requireNonNull(clientSecret, "clientSecret");
        this.roleGroupParent = roleGroupParent;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Set<UserRole> roles(final String subject) {
        return roleSet(groups(subject));
    }

    @Override
    public Optional<Set<UserRole>> activeRoles(final String subject) {
        Map<String, Object> user;
        try {
            user = client.get().uri(admin("users", subject))
                    .header("Authorization", "Bearer " + token())
                    .retrieve().body(OBJECT);
        } catch (RestClientResponseException failure) {
            if (failure.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                log.info("The account is missing at Keycloak.");
                return Optional.empty();
            }
            throw new IdentityProviderUnavailableException("Keycloak refused to read the account. status="
                    + failure.getStatusCode().value(), failure);
        } catch (RestClientException failure) {
            throw new IdentityProviderUnavailableException("Keycloak is not reachable to read the account.", failure);
        }
        if (user == null || !Boolean.TRUE.equals(user.get("enabled"))) {
            log.info("The account is disabled at Keycloak.");
            return Optional.empty();
        }
        return Optional.of(roles(subject));
    }

    @Override
    public void grant(final String subject, final UserRole role) {
        if (groups(subject).containsKey(role)) {
            log.debug("Role already granted at Keycloak. role={}", role);
            return;
        }
        String group = groupId(role);
        call(() -> join(subject, group), "grant " + role);
        log.info("Role granted at Keycloak. role={}", role);
    }

    @Override
    public Set<UserRole> replaceRoles(final String subject, final Set<UserRole> roles) {
        Map<UserRole, List<String>> current = groups(subject);
        Set<UserRole> before = roleSet(current);

        List<Change> changes = new ArrayList<>();
        current.forEach((role, ids) -> {
            if (!roles.contains(role)) {
                ids.forEach(id -> changes.add(new Change(role, id, false)));
            }
        });
        for (UserRole role : roles) {
            if (!current.containsKey(role)) {
                changes.add(new Change(role, groupId(role), true));
            }
        }

        Deque<Change> applied = new ArrayDeque<>();
        try {
            for (Change change : changes) {
                apply(subject, change);
                applied.push(change);
            }
        } catch (IdentityProviderUnavailableException failure) {
            revert(subject, applied);
            throw failure;
        }
        log.info("Roles replaced at Keycloak. changes={}", changes.size());
        return before;
    }

    private void apply(final String subject, final Change change) {
        if (change.join()) {
            call(() -> join(subject, change.groupId()), "grant " + change.role());
        } else {
            call(() -> leave(subject, change.groupId()), "revoke " + change.role());
        }
    }

    private void revert(final String subject, final Deque<Change> applied) {
        for (Change change : applied) {
            try {
                apply(subject, new Change(change.role(), change.groupId(), !change.join()));
            } catch (IdentityProviderUnavailableException failure) {
                log.error("Role change not set back at Keycloak; reload the roles of the profile. role={}, "
                        + "reason={}", change.role(), failure.getMessage());
            }
        }
    }

    /** The role groups of the user: role to the ids of the groups at the exact path of the role. */
    private Map<UserRole, List<String>> groups(final String subject) {
        List<Map<String, Object>> groups = call(() -> client.get()
                .uri(admin("users", subject, "groups"))
                .header("Authorization", "Bearer " + token())
                .retrieve().body(GROUPS), "read the groups");
        Map<UserRole, List<String>> result = new EnumMap<>(UserRole.class);
        for (Map<String, Object> group : Objects.requireNonNullElse(groups, List.<Map<String, Object>>of())) {
            Object path = group.get("path");
            Object id = group.get("id");
            if (path != null && id != null) {
                KeycloakGroupAuthoritiesMapper.roleOf(roleGroupParent, path.toString())
                        .ifPresent(role -> result.computeIfAbsent(role, key -> new ArrayList<>()).add(id.toString()));
            }
        }
        return result;
    }

    private String groupId(final UserRole role) {
        String path = KeycloakGroupAuthoritiesMapper.rolePath(roleGroupParent, role);
        Map<String, Object> group = call(() -> client.get()
                .uri(admin(("group-by-path" + path).split("/")))
                .header("Authorization", "Bearer " + token())
                .retrieve().body(OBJECT), "find the group of " + role);
        return Optional.ofNullable(group).map(found -> found.get("id")).map(Object::toString)
                .orElseThrow(() -> new IdentityProviderUnavailableException(
                        "Keycloak has no group for the role. role=" + role));
    }

    private Void join(final String subject, final String groupId) {
        client.put().uri(admin("users", subject, "groups", groupId))
                .header("Authorization", "Bearer " + token()).retrieve().toBodilessEntity();
        return null;
    }

    private Void leave(final String subject, final String groupId) {
        client.delete().uri(admin("users", subject, "groups", groupId))
                .header("Authorization", "Bearer " + token()).retrieve().toBodilessEntity();
        return null;
    }

    /** Returns a valid access token of the service account; asks Keycloak for a new one shortly before it expires. */
    private synchronized String token() {
        Instant now = clock.instant();
        if (accessToken == null || !now.isBefore(accessTokenExpiry)) {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            Map<String, Object> answer = client.post().uri(URI.create(tokenUri))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(OBJECT);
            Object token = answer == null ? null : answer.get("access_token");
            if (token == null) {
                throw new IdentityProviderUnavailableException("Keycloak issued no access token.");
            }
            long lifetime = answer.get("expires_in") instanceof Number seconds ? seconds.longValue() : 0;
            accessToken = token.toString();
            accessTokenExpiry = now.plusSeconds(Math.max(lifetime - TOKEN_MARGIN_SECONDS, 0));
            log.debug("Keycloak admin token renewed. lifetime={}", lifetime);
        }
        return accessToken;
    }

    private URI admin(final String... segments) {
        return UriComponentsBuilder.fromUriString(adminBase)
                .pathSegment(segments)
                .build().encode().toUri();
    }

    private static <T> T call(final Supplier<T> request, final String action) {
        try {
            return request.get();
        } catch (RestClientResponseException failure) {
            throw new IdentityProviderUnavailableException("Keycloak refused to " + action + ". status="
                    + failure.getStatusCode().value(), failure);
        } catch (RestClientException failure) {
            throw new IdentityProviderUnavailableException("Keycloak is not reachable to " + action + ".", failure);
        }
    }

    private static Set<UserRole> roleSet(final Map<UserRole, List<String>> groups) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        result.addAll(groups.keySet());
        return result;
    }

    /**
     * One change of a group membership.
     *
     * @param role    the role of the group.
     * @param groupId the id of the group.
     * @param join    {@code true} to join the group, {@code false} to leave it.
     */
    private record Change(UserRole role, String groupId, boolean join) {
    }
}
