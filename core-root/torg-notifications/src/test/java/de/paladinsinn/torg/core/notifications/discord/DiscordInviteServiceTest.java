/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Invitations per person (I2, ADR-055) against WireMock. Codes and ids are synthetic. */
@WireMockTest
class DiscordInviteServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-21T10:00:00Z");
    private static final SenderProfile WITHOUT_ROLES = new SenderProfile("faction-b", "Faction B", null, null, null,
            null, "200000000000000002", Map.of("welcome", "300000000000000003", "broken", "300000000000000008"), null,
            null);

    private final List<Record> audit = new ArrayList<>();
    private DiscordClient client;
    private DiscordInviteService service;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wireMock) {
        client = DiscordNotificationChannelTest.client(wireMock.getHttpBaseUrl());
        service = service(client, new InviteRateLimiter(5, Duration.ofHours(1), Clock.fixed(NOW, ZoneOffset.UTC)));
    }

    private DiscordInviteService service(DiscordClient discord, InviteRateLimiter limiter) {
        return new DiscordInviteService(discord, tenant -> switch (tenant) {
            case "faction-a" -> Optional.of(DiscordNotificationChannelTest.SENDER);
            case "faction-b" -> Optional.of(WITHOUT_ROLES);
            default -> Optional.empty();
        }, limiter, audit::add, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static InviteRequest request(String tenant, String purpose, String target, boolean roles) {
        return new InviteRequest(tenant, purpose, "caller-1", "operative-7", Optional.ofNullable(target), roles);
    }

    @Test
    void createsAUniqueSingleUseShortLivedInvitationForOnePersonWithRoles() {
        var invite = service.create(request("faction-a", "welcome", "100000000000000001", true));

        assertThat(invite.code()).isEqualTo("SyntheticCode1");
        assertThat(invite.url()).isEqualTo("https://discord.gg/SyntheticCode1");
        assertThat(invite.expiresAt()).isEqualTo(NOW.plusSeconds(3600));
        assertThat(invite.toString()).doesNotContain("SyntheticCode1");
        verify(postRequestedFor(urlEqualTo("/api/v10/channels/300000000000000003/invites"))
                .withRequestBody(equalToJson("{\"max_age\":3600,\"max_uses\":1,\"unique\":true,\"temporary\":false,"
                        + "\"target_user_ids\":[\"100000000000000001\"],\"role_ids\":[\"400000000000000004\"]}")));
        assertThat(audit).singleElement().isInstanceOfSatisfying(DiscordInviteCreated.class, event -> {
            assertThat(event.tenant()).isEqualTo("faction-a");
            assertThat(event.callerId()).isEqualTo("caller-1");
            assertThat(event.subjectReference()).isEqualTo("operative-7");
            assertThat(event.targeted()).isTrue();
            assertThat(event.rolesGranted()).isTrue();
            assertThat(event.toString()).doesNotContain("SyntheticCode1", "100000000000000001");
        });
    }

    @Test
    void anUntargetedInvitationGrantsNoRolesWithoutConfiguredRoles() {
        service.create(request("faction-b", "welcome", null, true));

        verify(postRequestedFor(urlEqualTo("/api/v10/channels/300000000000000003/invites"))
                .withRequestBody(equalToJson("{\"max_age\":86400,\"max_uses\":1,\"unique\":true,\"temporary\":false}")));
        assertThat(audit).singleElement().isInstanceOfSatisfying(DiscordInviteCreated.class, event -> {
            assertThat(event.targeted()).isFalse();
            assertThat(event.rolesGranted()).isFalse();
        });
    }

    @Test
    void rolesAreGrantedOnlyOnRequest() {
        service.create(request("faction-a", "welcome", null, false));
        assertThat(audit).singleElement().isInstanceOfSatisfying(DiscordInviteCreated.class,
                event -> assertThat(event.rolesGranted()).isFalse());
    }

    @Test
    void unknownTenantsAndPurposesAreRejected() {
        assertThatThrownBy(() -> service.create(request("unknown", "welcome", null, false)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(request("faction-a", "unknown", null, false)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theRateLimitStopsACallerWithTooManyInvitations() {
        var limited = service(client, new InviteRateLimiter(1, Duration.ofHours(1), Clock.fixed(NOW, ZoneOffset.UTC)));
        limited.create(request("faction-a", "welcome", null, false));
        assertThatThrownBy(() -> limited.create(request("faction-a", "welcome", null, false)))
                .isInstanceOf(InviteLimitExceededException.class);
    }

    @Test
    void refusalsOfDiscordNameOnlyAReason() {
        assertThatThrownBy(() -> service.create(request("faction-b", "broken", null, false)))
                .isInstanceOfSatisfying(DiscordInviteException.class,
                        failure -> assertThat(failure.reasonCode()).isEqualTo("discord-50013"));

        var mocked = mock(DiscordClient.class);
        when(mocked.createInvite(anyString(), any())).thenReturn(
                new DiscordResponse(200, Map.of("code", "bad code!"), Duration.ZERO),
                new DiscordResponse(DiscordResponse.UNREACHABLE, Map.of(), Duration.ZERO),
                new DiscordResponse(400, Map.of("code", "x"), Duration.ZERO));
        var withMock = service(mocked, new InviteRateLimiter(9, Duration.ofHours(1), Clock.systemUTC()));
        for (var reason : List.of("discord-200", "discord-unreachable", "discord-400")) {
            assertThatThrownBy(() -> withMock.create(request("faction-a", "welcome", null, false)))
                    .isInstanceOfSatisfying(DiscordInviteException.class,
                            failure -> assertThat(failure.reasonCode()).isEqualTo(reason));
        }
        var empty = mock(DiscordClient.class);
        when(empty.createInvite(anyString(), any())).thenReturn(new DiscordResponse(200, Map.of(), Duration.ZERO));
        assertThatThrownBy(() -> service(empty, new InviteRateLimiter(9, Duration.ofHours(1), Clock.systemUTC()))
                .create(request("faction-a", "welcome", null, false))).isInstanceOf(DiscordInviteException.class);
        assertThat(audit).isEmpty();
    }

    @Test
    void revokesOwnInvitationsAndTreatsVanishedOnesAsRevoked() {
        service.revoke("faction-a", "caller-1", "SyntheticCode1");
        service.revoke("faction-a", "caller-1", "UnknownCode");
        service.revoke("faction-a", "caller-1", "VanishedCode");

        verify(deleteRequestedFor(urlEqualTo("/api/v10/invites/SyntheticCode1")));
        verify(0, deleteRequestedFor(urlEqualTo("/api/v10/invites/UnknownCode")));
        assertThat(audit).hasSize(3).allSatisfy(event -> assertThat(event).isInstanceOf(DiscordInviteRevoked.class)
                .extracting(Object::toString).asString().doesNotContain("SyntheticCode1"));
    }

    @Test
    void invitationsOfOtherServersOrChannelsAreNeverRevoked() {
        for (var code : List.of("ForeignGuildCode", "ForeignChannelCode", "NoGuildCode", "NoChannelCode")) {
            assertThatThrownBy(() -> service.revoke("faction-a", "caller-1", code)).as(code)
                    .isInstanceOfSatisfying(DiscordInviteException.class,
                            failure -> assertThat(failure.reasonCode()).isEqualTo("discord-foreign-invite"));
            verify(0, deleteRequestedFor(urlEqualTo("/api/v10/invites/" + code)));
        }
        assertThatThrownBy(() -> service.revoke("unknown", "caller-1", "SyntheticCode1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(audit).isEmpty();
    }

    @Test
    void failedLookupsAndDeletionsAreReported() {
        assertThatThrownBy(() -> service.revoke("faction-a", "caller-1", "GetBrokenCode"))
                .isInstanceOfSatisfying(DiscordInviteException.class,
                        failure -> assertThat(failure.reasonCode()).isEqualTo("discord-0"));
        assertThatThrownBy(() -> service.revoke("faction-a", "caller-1", "BrokenCode"))
                .isInstanceOf(DiscordInviteException.class);
        assertThat(audit).isEmpty();
    }

    @Test
    void revocationsCountTowardsTheRateLimit() {
        var limited = service(client, new InviteRateLimiter(1, Duration.ofHours(1), Clock.fixed(NOW, ZoneOffset.UTC)));
        limited.revoke("faction-a", "caller-1", "UnknownCode");
        assertThatThrownBy(() -> limited.revoke("faction-a", "caller-1", "UnknownCode"))
                .isInstanceOf(InviteLimitExceededException.class);
    }

    @Test
    void requestsCheckTheTargetAndHideItInTheirText() {
        var request = request("faction-a", "welcome", "100000000000000001", false);
        assertThat(request.toString()).isEqualTo("InviteRequest[faction-a, welcome, targeted=true]");
        assertThat(new InviteRequest("t", "p", "c", null, null, false).targetUserId()).isEmpty();
        assertThatThrownBy(() -> request("t", "p", "<@1>", false)).isInstanceOf(IllegalArgumentException.class);
    }
}
