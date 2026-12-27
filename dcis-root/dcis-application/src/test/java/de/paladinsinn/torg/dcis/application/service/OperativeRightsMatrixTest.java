/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Who deletes, reactivates, changes, and assigns an operative in which state (ADR-041): every role against every state
 * through the use cases. {@code ok} is a change, {@code same} an accepted request that changes nothing, {@code denied}
 * the answer 403, and {@code frozen} the answer 409.
 */
class OperativeRightsMatrixTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC);
    private static final String FACTION = "syn-alpha";
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-0000000000f1");

    private final OperativePersistencePort persistence = mock(OperativePersistencePort.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final CatalogReferencePort catalog = mock(CatalogReferencePort.class);
    private final ArbitrationFixtures.RecordingEvents events = new ArbitrationFixtures.RecordingEvents();
    private final TitleImages images = new TitleImages(mock(OperativePortraitPort.class),
            mock(ImageReferencePort.class));
    private final UserProfile handler = UserProfile.newFor("https://sso.example.invalid", "sub-syn", "syn-handler",
            "SYN Handler", null, Set.of(UserRole.HANDLER), CLOCK);
    private OperativeService operatives;
    private OperativeOwnerService owners;

    @BeforeEach
    void setUp() {
        when(catalog.isKnownFaction(FACTION)).thenReturn(true);
        when(catalog.isKnownCosm(any())).thenReturn(true);
        when(persistence.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(profiles.findById(handler.getId())).thenReturn(Optional.of(handler));
        operatives = new OperativeService(persistence, catalog, images, new OperativeNamingPolicy(),
                new OperativeProfilePolicy(), new HistoryService(mock(HistoryPersistencePort.class),
                (key, arguments) -> key, CLOCK), events, CLOCK);
        owners = new OperativeOwnerService(persistence, profiles, images, events, CLOCK);
    }

    private static OperativeCaller caller(final String role) {
        return switch (role) {
            case "anonymous" -> OperativeCaller.anonymous();
            case "owner" -> new OperativeCaller("syn-owner", Set.of("HANDLER"), OWNER);
            case "player" -> new OperativeCaller("syn-player", Set.of("HANDLER"), UUID.randomUUID());
            default -> new OperativeCaller("syn-" + role, Set.of(role.toUpperCase(Locale.ROOT)), UUID.randomUUID());
        };
    }

    private Operative stored(final String state) {
        Operative active = Operative.newFor(FACTION, state.startsWith("ownerless") ? null : OWNER, CLOCK).toBuilder()
                .name("Syn-Runner").description("Syn text").build();
        Operative result = switch (state) {
            case "retired" -> active.retire(CLOCK);
            case "deleted", "ownerless-deleted" -> active.pseudonymize(CLOCK);
            default -> active;
        };
        when(persistence.findById(result.getId())).thenReturn(Optional.of(result));
        return result;
    }

    private String outcome(final Operative stored, final Runnable action) {
        int before = events.all.size();
        try {
            action.run();
            return events.all.size() == before ? "same" : "ok";
        } catch (OperativeAccessDeniedException denied) {
            assertThat(events.all).hasSize(before);
            return "denied";
        } catch (OperativePseudonymizedException frozen) {
            assertThat(events.all).hasSize(before);
            return "frozen";
        }
    }

    @ParameterizedTest(name = "{0} on {1}: delete={2}, reactivate={3}, change={4}, assign={5}")
    @CsvSource({
            "owner,     active,            ok,     same,   ok,     denied",
            "owner,     retired,           ok,     ok,     ok,     denied",
            "owner,     deleted,           frozen, ok,     frozen, denied",
            "player,    active,            denied, denied, denied, denied",
            "player,    retired,           denied, denied, denied, denied",
            "player,    deleted,           denied, denied, denied, denied",
            "player,    ownerless,         denied, denied, denied, denied",
            "player,    ownerless-deleted, denied, denied, denied, denied",
            "commander, active,            denied, denied, denied, denied",
            "commander, retired,           denied, denied, denied, denied",
            "commander, deleted,           denied, denied, denied, denied",
            "commander, ownerless,         denied, denied, denied, denied",
            "orga,      active,            denied, denied, ok,     ok",
            "orga,      retired,           denied, denied, ok,     ok",
            "orga,      deleted,           denied, denied, frozen, ok",
            "orga,      ownerless,         denied, denied, ok,     ok",
            "orga,      ownerless-deleted, denied, denied, frozen, ok",
            "judge,     active,            ok,     same,   denied, ok",
            "judge,     retired,           ok,     ok,     denied, ok",
            "judge,     deleted,           frozen, ok,     denied, ok",
            "judge,     ownerless,         ok,     same,   denied, ok",
            "judge,     ownerless-deleted, frozen, ok,     denied, ok",
            "admin,     active,            ok,     same,   ok,     ok",
            "admin,     retired,           ok,     ok,     ok,     ok",
            "admin,     deleted,           frozen, ok,     frozen, ok",
            "admin,     ownerless,         ok,     same,   ok,     ok",
            "admin,     ownerless-deleted, frozen, ok,     frozen, ok",
            "anonymous, active,            denied, denied, denied, denied",
            "anonymous, retired,           denied, denied, denied, denied",
            "anonymous, deleted,           denied, denied, denied, denied",
            "anonymous, ownerless,         denied, denied, denied, denied"})
    void theRoleAndTheStateDecide(final String role, final String state, final String delete, final String reactivate,
                                  final String change, final String assign) {
        Operative stored = stored(state);
        OperativeCaller caller = caller(role);
        UUID id = stored.getId();

        assertThat(List.of(
                outcome(stored, () -> operatives.pseudonymize(FACTION, id, caller)),
                outcome(stored, () -> operatives.reactivate(FACTION, id, caller)),
                outcome(stored, () -> operatives.save(FACTION,
                        stored.toBuilder().name("Syn-Changed").description("Changed").build(), caller)),
                outcome(stored, () -> owners.assignOwner(FACTION, id, handler.getId(), null, caller))))
                .containsExactly(delete, reactivate, change, assign);
    }
}
