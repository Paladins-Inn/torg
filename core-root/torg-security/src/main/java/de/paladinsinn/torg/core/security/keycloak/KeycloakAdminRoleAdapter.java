/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.keycloak;

import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;

/**
 * The roles of a user at Keycloak through the Keycloak Admin REST API (ADR-056, ADR-064). A role is the group at the
 * exact path of the role ({@link RoleGroupMapping#groupPathOf(String)}); other groups of the user stay untouched. The
 * Keycloak user id is the OpenID Connect subject.
 *
 * <p>The adapter signs in with the client credentials of the one SSO client of the application, whose service account
 * has the roles {@code view-users}, {@code manage-users}, which also covers the creation of groups, and
 * {@code query-groups} of {@code realm-management}. It keeps the access token until shortly before it expires. A missing group of a scoped
 * role, for example {@code /torg-codex/editors/<codex-id>}, is created first, with its missing parents; a missing group
 * of a fixed role is an error. Every failure of Keycloak becomes an {@link IdentityProviderUnavailableException}; a
 * change of several groups that fails half-way sets back the memberships it changed before. Groups that it created stay:
 * they are empty and the next grant uses them. Logs carry no subject and no user name.</p>
 */
@Slf4j
public class KeycloakAdminRoleAdapter implements IdentityProviderRolePort {
    /** The token is renewed this many seconds before it expires. */
    static final long TOKEN_MARGIN_SECONDS = 30;
    /** The number of groups of a user that one request reads. */
    static final int DEFAULT_PAGE_SIZE = 100;
    private static final String AUTHORIZATION = "Authorization";
    private static final String BEARER = "Bearer ";
    private static final String GROUPS = "groups";
    private static final ParameterizedTypeReference<List<Map<String, Object>>> GROUP_LIST =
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
    private final RoleGroupMapping mapping;
    private final Clock clock;
    private final int pageSize;

    private String accessToken;
    private Instant accessTokenExpiry = Instant.MIN;

    /**
     * @param client       the HTTP client, with its timeouts.
     * @param issuer       the issuer of the realm, for example {@code https://sso.example.org/realms/syn}.
     * @param clientId     the client id of the SSO client.
     * @param clientSecret the client secret of the SSO client.
     * @param mapping      the role groups of the application.
     * @param clock        the clock of the token expiry.
     */
    public KeycloakAdminRoleAdapter(final RestClient client, final String issuer, final String clientId,
                                    final String clientSecret, final RoleGroupMapping mapping, final Clock clock) {
        this(client, issuer, clientId, clientSecret, mapping, clock, DEFAULT_PAGE_SIZE);
    }

    /**
     * @param client       the HTTP client, with its timeouts.
     * @param issuer       the issuer of the realm.
     * @param clientId     the client id of the SSO client.
     * @param clientSecret the client secret of the SSO client.
     * @param mapping      the role groups of the application.
     * @param clock        the clock of the token expiry.
     * @param pageSize     the number of groups of a user that one request reads; at least one.
     */
    // Explicit constructor: it derives the token and admin URIs from the issuer and validates them.
    KeycloakAdminRoleAdapter(final RestClient client, final String issuer, final String clientId,
                             final String clientSecret, final RoleGroupMapping mapping, final Clock clock,
                             final int pageSize) {
        this.client = Objects.requireNonNull(client, "client");
        String realm = StringUtils.trimTrailingCharacter(Objects.requireNonNull(issuer, "issuer"), '/');
        int index = realm.lastIndexOf("/realms/");
        if (index < 0) {
            throw new IllegalArgumentException("The issuer is no Keycloak realm URL.");
        }
        if (pageSize < 1) {
            throw new IllegalArgumentException("The page size must be at least 1.");
        }
        this.tokenUri = realm + "/protocol/openid-connect/token";
        this.adminBase = realm.substring(0, index) + "/admin" + realm.substring(index);
        this.clientId = Objects.requireNonNull(clientId, "clientId");
        this.clientSecret = Objects.requireNonNull(clientSecret, "clientSecret");
        this.mapping = Objects.requireNonNull(mapping, "mapping");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.pageSize = pageSize;
    }

    @Override
    public Set<String> roles(final String subject) {
        return new TreeSet<>(groups(subject).keySet());
    }

    @Override
    public Optional<Set<String>> activeRoles(final String subject) {
        Map<String, Object> user;
        try {
            user = client.get().uri(admin("users", subject))
                    .header(AUTHORIZATION, BEARER + token())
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
    public Set<String> replaceRoles(final String subject, final Set<String> roles) {
        Objects.requireNonNull(roles, "roles");
        Set<String> wanted = mapping.catalogue().knownOf(roles);
        if (wanted.size() != roles.size()) {
            throw new IllegalArgumentException("A role is not in the role catalogue.");
        }
        Map<String, List<String>> current = groups(subject);
        Set<String> before = new TreeSet<>(current.keySet());

        List<Change> changes = new ArrayList<>();
        current.forEach((role, ids) -> {
            if (!wanted.contains(role)) {
                ids.forEach(id -> changes.add(new Change(role, id, false)));
            }
        });
        Deque<Change> applied = new ArrayDeque<>();
        try {
            for (String role : wanted) {
                if (!current.containsKey(role)) {
                    changes.add(new Change(role, groupId(role), true));
                }
            }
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
    private Map<String, List<String>> groups(final String subject) {
        Map<String, List<String>> result = new TreeMap<>();
        int first = 0;
        List<Map<String, Object>> page;
        do {
            int offset = first;
            page = Objects.requireNonNullElse(call(() -> client.get()
                    .uri(admin(Map.of("first", offset, "max", pageSize), "users", subject, GROUPS))
                    .header(AUTHORIZATION, BEARER + token())
                    .retrieve().body(GROUP_LIST), "read the groups"), List.of());
            for (Map<String, Object> group : page) {
                Object path = group.get("path");
                Object id = group.get("id");
                if (path != null && id != null) {
                    mapping.roleOf(path.toString())
                            .ifPresent(role -> result.computeIfAbsent(role, key -> new ArrayList<>())
                                    .add(id.toString()));
                }
            }
            first += pageSize;
        } while (page.size() >= pageSize);
        return result;
    }

    /** The id of the group of a role; creates the group of a scoped role and its missing parents. */
    private String groupId(final String role) {
        String path = mapping.groupPathOf(role);
        Optional<String> found = findGroup(path);
        if (found.isPresent()) {
            return found.get();
        }
        if (mapping.catalogue().familyOf(role).isEmpty()) {
            throw new IdentityProviderUnavailableException("Keycloak has no group for the role. role=" + role, null);
        }
        return createGroup(path);
    }

    private String createGroup(final String path) {
        int separator = path.lastIndexOf('/');
        String parentPath = path.substring(0, separator);
        String name = path.substring(separator + 1);
        String parentId = parentPath.isEmpty() ? null : findGroup(parentPath).orElseGet(() -> createGroup(parentPath));
        URI target = parentId == null ? admin(GROUPS) : admin(GROUPS, parentId, "children");
        ResponseEntity<Void> created = call(() -> client.post().uri(target)
                .header(AUTHORIZATION, BEARER + token())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("name", name))
                .retrieve().toBodilessEntity(), "create a role group");
        log.info("Role group created at Keycloak. depth={}", path.chars().filter(c -> c == '/').count());
        URI location = created.getHeaders().getLocation();
        if (location != null) {
            String raw = location.getPath();
            return raw.substring(raw.lastIndexOf('/') + 1);
        }
        return findGroup(path).orElseThrow(() -> new IdentityProviderUnavailableException(
                "Keycloak did not return the created role group.", null));
    }

    /** Finds a group by its full path; empty if Keycloak has none at the path. */
    private Optional<String> findGroup(final String path) {
        String[] segments = ("group-by-path" + path).split("/");
        Map<String, Object> group;
        try {
            group = client.get().uri(admin(segments))
                    .header(AUTHORIZATION, BEARER + token())
                    .retrieve().body(OBJECT);
        } catch (RestClientResponseException failure) {
            if (failure.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return Optional.empty();
            }
            throw new IdentityProviderUnavailableException("Keycloak refused to find a role group. status="
                    + failure.getStatusCode().value(), failure);
        } catch (RestClientException failure) {
            throw new IdentityProviderUnavailableException("Keycloak is not reachable to find a role group.", failure);
        }
        return Optional.ofNullable(group).map(value -> value.get("id")).map(Object::toString);
    }

    private Void join(final String subject, final String groupId) {
        client.put().uri(admin("users", subject, GROUPS, groupId))
                .header(AUTHORIZATION, BEARER + token()).retrieve().toBodilessEntity();
        return null;
    }

    private Void leave(final String subject, final String groupId) {
        client.delete().uri(admin("users", subject, GROUPS, groupId))
                .header(AUTHORIZATION, BEARER + token()).retrieve().toBodilessEntity();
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
            Map<String, Object> answer = call(() -> client.post().uri(URI.create(tokenUri))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(OBJECT), "issue an access token");
            Object token = answer == null ? null : answer.get("access_token");
            if (token == null) {
                throw new IdentityProviderUnavailableException("Keycloak issued no access token.", null);
            }
            long lifetime = answer.get("expires_in") instanceof Number seconds ? seconds.longValue() : 0;
            accessToken = token.toString();
            accessTokenExpiry = now.plusSeconds(Math.max(lifetime - TOKEN_MARGIN_SECONDS, 0));
            log.debug("Keycloak admin token renewed. lifetime={}", lifetime);
        }
        return accessToken;
    }

    private URI admin(final String... segments) {
        return admin(Map.of(), segments);
    }

    private URI admin(final Map<String, Object> query, final String... segments) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(adminBase).pathSegment(segments);
        new TreeMap<>(query).forEach(builder::queryParam);
        return builder.build().encode().toUri();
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

    /**
     * One change of a group membership.
     *
     * @param role    the role of the group.
     * @param groupId the id of the group.
     * @param join    {@code true} to join the group, {@code false} to leave it.
     */
    private record Change(String role, String groupId, boolean join) {
    }
}
