/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort.DuplicateDisplayNameException;
import de.paladinsinn.torg.codex.data.model.EditorialIdentity;
import de.paladinsinn.torg.codex.data.repository.editorial.EditorialIdentityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the identity resolution, the display names, and the rename of {@link JpaEditorialIdentityAdapter}
 * with a mocked repository, including the retry and the name collision branches that a single database cannot
 * produce deterministically.
 */
class JpaEditorialIdentityAdapterTest {

    private static final String ISSUER = "https://issuer.example.test";
    private static final String SUBJECT = "subject-1";

    private final EditorialIdentityRepository identities = mock(EditorialIdentityRepository.class);
    private final JpaEditorialAuditAdapter audit = mock(JpaEditorialAuditAdapter.class);
    private final JpaEditorialIdentityAdapter adapter = new JpaEditorialIdentityAdapter(identities, audit);

    private EditorialIdentity identity(UUID id, String name, Instant closedAt) {
        EditorialIdentity identity = mock(EditorialIdentity.class);
        when(identity.getId()).thenReturn(id);
        when(identity.getDisplayName()).thenReturn(name);
        when(identity.getClosedAt()).thenReturn(closedAt);
        return identity;
    }

    private EditorialIdentity stubSave() {
        EditorialIdentity saved = identity(UUID.randomUUID(), "saved", null);
        when(identities.saveAndFlush(any(EditorialIdentity.class))).thenReturn(saved);
        return saved;
    }

    @Test
    void unverifiedIdentityIsRejected() {
        assertThatThrownBy(() -> adapter.resolveActive(null, SUBJECT, "n")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.resolveActive(" ", SUBJECT, "n")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.resolveActive(ISSUER, null, "n")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.resolveActive(ISSUER, "", "n")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void existingActiveIdentityIsReturned() {
        UUID id = UUID.randomUUID();
        var existing = identity(id, "n", null);
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.of(existing));

        assertThat(adapter.resolveActive(ISSUER, SUBJECT, "n")).contains(id);
        verify(identities, never()).saveAndFlush(any());
    }

    @Test
    void closedIdentityIsNotActive() {
        var closed = identity(UUID.randomUUID(), "n", Instant.parse("2026-01-01T00:00:00Z"));
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.of(closed));

        assertThat(adapter.resolveActive(ISSUER, SUBJECT, "n")).isEmpty();
    }

    @Test
    void newIdentityTakesThePreferredUsernameWhenFree() {
        var saved = stubSave();
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.empty());

        assertThat(adapter.resolveActive(ISSUER, SUBJECT, "  alice  ")).contains(saved.getId());
        verify(identities).existsByDisplayName("alice");
    }

    @Test
    void takenUsernameGetsTheIssuerQualifier() {
        stubSave();
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.empty());
        when(identities.existsByDisplayName("alice")).thenReturn(true);

        adapter.resolveActive(ISSUER, SUBJECT, "alice");

        verify(identities).existsByDisplayName("alice (" + ISSUER + ")");
        verify(identities).saveAndFlush(org.mockito.ArgumentMatchers.argThat(
                (EditorialIdentity created) -> created != null));
    }

    @Test
    void takenUsernameAndQualifiedNameFallBackToTheSubject() {
        stubSave();
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.empty());
        when(identities.existsByDisplayName("alice")).thenReturn(true);
        when(identities.existsByDisplayName("alice (" + ISSUER + ")")).thenReturn(true);
        String fallback = SUBJECT + " (" + ISSUER + ")";
        when(identities.existsByDisplayName(fallback)).thenReturn(true);

        adapter.resolveActive(ISSUER, SUBJECT, "alice");

        verify(identities).existsByDisplayName(fallback + " 2");
    }

    @Test
    void missingOrBlankUsernameFallsBackToTheSubject() {
        stubSave();
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.empty());

        adapter.resolveActive(ISSUER, SUBJECT, null);
        adapter.resolveActive(ISSUER, SUBJECT, "  ");

        verify(identities, org.mockito.Mockito.times(2)).existsByDisplayName(SUBJECT + " (" + ISSUER + ")");
    }

    @Test
    void simultaneousFirstLoginReturnsTheIdentityThatWonTheRace() {
        UUID id = UUID.randomUUID();
        var winner = identity(id, "n", null);
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.empty())
                .thenReturn(Optional.of(winner));
        when(identities.saveAndFlush(any(EditorialIdentity.class))).thenThrow(new DataIntegrityViolationException("x"));

        assertThat(adapter.resolveActive(ISSUER, SUBJECT, "n")).contains(id);
    }

    @Test
    void repeatedConflictWithoutWinnerIsRethrownAfterThreeAttempts() {
        when(identities.findByIssuerAndSubject(ISSUER, SUBJECT)).thenReturn(Optional.empty());
        when(identities.saveAndFlush(any(EditorialIdentity.class))).thenThrow(new DataIntegrityViolationException("x"));

        assertThatThrownBy(() -> adapter.resolveActive(ISSUER, SUBJECT, "n"))
                .isInstanceOf(DataIntegrityViolationException.class);
        verify(identities, org.mockito.Mockito.times(3)).saveAndFlush(any());
    }

    @Test
    void displayNameIsReadFromTheIdentity() {
        UUID id = UUID.randomUUID();
        var editor = identity(id, "Synthetic Editor", null);
        when(identities.findById(id)).thenReturn(Optional.of(editor));

        assertThat(adapter.displayName(id)).contains("Synthetic Editor");
        assertThat(adapter.displayName(UUID.randomUUID())).isEmpty();
    }

    @Test
    void activeEditorsAreListedInRepositoryOrder() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        var a = identity(first, "a", null);
        var b = identity(second, "b", null);
        when(identities.findAllByClosedAtIsNullOrderByDisplayNameAscIdAsc()).thenReturn(List.of(a, b));

        assertThat(adapter.active()).extracting(editor -> editor.id(), editor -> editor.displayName())
                .containsExactly(org.assertj.core.groups.Tuple.tuple(first, "a"),
                        org.assertj.core.groups.Tuple.tuple(second, "b"));
    }

    @Test
    void renameOfUnknownOrClosedEditorIsRefused() {
        UUID unknown = UUID.randomUUID();
        UUID closed = UUID.randomUUID();
        var closedIdentity = identity(closed, "n", Instant.parse("2026-01-01T00:00:00Z"));
        when(identities.findById(closed)).thenReturn(Optional.of(closedIdentity));

        assertThat(adapter.rename(UUID.randomUUID(), unknown, "x")).isFalse();
        assertThat(adapter.rename(UUID.randomUUID(), closed, "x")).isFalse();
        verify(audit, never()).append(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void renameToTheCurrentNameChangesNothing() {
        UUID id = UUID.randomUUID();
        var same = identity(id, "same", null);
        when(identities.findById(id)).thenReturn(Optional.of(same));

        assertThat(adapter.rename(UUID.randomUUID(), id, "same")).isTrue();
        verify(identities, never()).saveAndFlush(any());
    }

    @Test
    void renameStoresTheNameAndAuditsTheChange() {
        UUID id = UUID.randomUUID();
        UUID actor = UUID.randomUUID();
        var identity = identity(id, "old", null);
        when(identities.findById(id)).thenReturn(Optional.of(identity));

        assertThat(adapter.rename(actor, id, "new")).isTrue();
        verify(identity).setDisplayName("new");
        verify(identities).saveAndFlush(identity);
        verify(audit).append(actor, "editor", id, "rename", 0L);
    }

    @Test
    void renameToATakenNameIsReportedAndNotAudited() {
        UUID id = UUID.randomUUID();
        var old = identity(id, "old", null);
        when(identities.findById(id)).thenReturn(Optional.of(old));
        when(identities.saveAndFlush(any(EditorialIdentity.class))).thenThrow(new DataIntegrityViolationException("x"));

        assertThatThrownBy(() -> adapter.rename(UUID.randomUUID(), id, "taken"))
                .isInstanceOf(DuplicateDisplayNameException.class);
        verify(audit, never()).append(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyLong());
    }
}
