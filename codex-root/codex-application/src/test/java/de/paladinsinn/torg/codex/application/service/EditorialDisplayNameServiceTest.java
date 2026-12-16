/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException.Reason;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames.Editor;
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Own-or-chief rule of editor display names (T054, FR-018): every editor renames themselves, the chief editor renames
 * anyone, a non-chief editor is denied foreign renames before the proposal is even examined, and blank, too long or
 * duplicate names are rejected with a {@code displayName} diagnostic while the stored name stays unchanged.
 */
class EditorialDisplayNameServiceTest {
    private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID CLOSED = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    private final Store store = new Store();
    private UUID actor = ALICE;
    private boolean chief;
    private boolean unavailable;
    private final EditorialPermissionsPort permissions = operation -> {
        if (unavailable) {
            throw new EditorialPermissionsPort.UnavailableException();
        }
        return new EditorialScope.Grants(chief, Set.of());
    };
    private final EditorialDisplayNameService service =
            new EditorialDisplayNameService(() -> Optional.ofNullable(actor), permissions, store);

    @Test
    void editorsRenameThemselvesAndSeeOnlyTheirOwnName() {
        assertThat(service.editors()).containsExactly(new Editor(ALICE, "alice", true));
        assertThat(service.rename(ALICE, "  Alice Liddell ")).isEqualTo(new Editor(ALICE, "Alice Liddell", true));
        assertThat(store.names).containsEntry(ALICE, "Alice Liddell");
        assertThat(store.renames).containsExactly(List.of(ALICE, ALICE));
        assertThat(service.current()).isEqualTo(new Editor(ALICE, "Alice Liddell", true));
    }

    @Test
    void theChiefRenamesAnyEditorAndSeesAllActiveEditors() {
        chief = true;
        assertThat(service.editors()).containsExactly(new Editor(ALICE, "alice", true), new Editor(BOB, "bob", false));
        assertThat(service.rename(BOB, "Robert")).isEqualTo(new Editor(BOB, "Robert", false));
        assertThat(store.names).containsEntry(BOB, "Robert");
        assertThat(store.renames).containsExactly(List.of(ALICE, BOB));
    }

    @Test
    void aNonChiefEditorCannotRenameAnotherEditorWhateverTheProposal() {
        for (String proposal : new String[]{"Robert", "", "alice", null}) {
            assertThat(reason(() -> service.rename(BOB, proposal))).as(proposal).isEqualTo(Reason.DENIED);
            assertThat(reason(() -> service.rename(UUID.randomUUID(), proposal))).as(proposal)
                    .isEqualTo(Reason.DENIED);
        }
        assertThat(store.names).containsEntry(BOB, "bob");
        assertThat(store.renames).isEmpty();
    }

    @Test
    void duplicatesAreRejectedWithAFieldDiagnosticAndChangeNothing() {
        var failure = failure(() -> service.rename(ALICE, " bob "));
        assertThat(failure.reason()).isEqualTo(Reason.INVALID);
        assertThat(failure.issues()).singleElement().satisfies(issue -> {
            assertThat(issue.field()).isEqualTo(EditorialDisplayNames.FIELD);
            assertThat(issue.code()).isEqualTo("taken");
            assertThat(issue.message()).doesNotContain("bob");
        });
        assertThat(store.names).containsEntry(ALICE, "alice").containsEntry(BOB, "bob");
        chief = true;
        assertThat(reason(() -> service.rename(BOB, "alice"))).isEqualTo(Reason.INVALID);
        assertThat(store.names).containsEntry(BOB, "bob");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t", "line\nbreak"})
    void blankOrControlCharacterNamesAreRejected(String proposal) {
        var failure = failure(() -> service.rename(ALICE, proposal));
        assertThat(failure.reason()).isEqualTo(Reason.INVALID);
        assertThat(failure.issues()).extracting(EditorialCatalog.Issue::field)
                .containsExactly(EditorialDisplayNames.FIELD);
        assertThat(store.names).containsEntry(ALICE, "alice");
    }

    @Test
    void missingAndTooLongNamesAreRejected() {
        assertThat(failure(() -> service.rename(ALICE, null)).issues()).extracting(EditorialCatalog.Issue::code)
                .containsExactly("required");
        String tooLong = "x".repeat(EditorialDisplayNames.MAX_LENGTH + 1);
        assertThat(failure(() -> service.rename(ALICE, tooLong)).issues()).extracting(EditorialCatalog.Issue::code)
                .containsExactly("length");
        assertThat(service.rename(ALICE, "y".repeat(EditorialDisplayNames.MAX_LENGTH)).displayName())
                .hasSize(EditorialDisplayNames.MAX_LENGTH);
    }

    @Test
    void unknownOrClosedEditorsAreNotFoundForTheChief() {
        chief = true;
        assertThat(reason(() -> service.rename(UUID.randomUUID(), "Nobody"))).isEqualTo(Reason.NOT_FOUND);
        assertThat(reason(() -> service.rename(CLOSED, "Nobody"))).isEqualTo(Reason.NOT_FOUND);
        assertThat(store.renames).isEmpty();
    }

    @Test
    void withoutAnActiveEditorEverythingIsDenied() {
        actor = null;
        assertThat(reason(service::current)).isEqualTo(Reason.DENIED);
        assertThat(reason(service::editors)).isEqualTo(Reason.DENIED);
        assertThat(reason(() -> service.rename(ALICE, "Alice"))).isEqualTo(Reason.DENIED);
        assertThat(store.renames).isEmpty();
    }

    @Test
    void anUnavailableAuthorizationServiceChangesNothing() {
        unavailable = true;
        assertThatThrownBy(() -> service.rename(BOB, "Robert"))
                .isInstanceOf(EditorialPermissionsPort.UnavailableException.class);
        assertThat(store.names).containsEntry(BOB, "bob");
    }

    private static Reason reason(Runnable call) {
        return failure(call).reason();
    }

    private static EditorialCatalogException failure(Runnable call) {
        try {
            call.run();
        } catch (EditorialCatalogException failure) {
            return failure;
        }
        throw new AssertionError("expected an editorial failure");
    }

    /** In-memory identity store with the uniqueness rule of the database. */
    private static final class Store implements EditorialIdentityPort {
        private final Map<UUID, String> names = new LinkedHashMap<>(Map.of(ALICE, "alice", BOB, "bob", CLOSED, "carol"));
        private final List<List<UUID>> renames = new ArrayList<>();

        @Override
        public Optional<UUID> resolveActive(String verifiedIssuer, String verifiedSubject, String preferredUsername) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<String> displayName(UUID editor) {
            return Optional.ofNullable(names.get(editor));
        }

        @Override
        public List<Editor> active() {
            return names.entrySet().stream().filter(entry -> !CLOSED.equals(entry.getKey()))
                    .map(entry -> new Editor(entry.getKey(), entry.getValue()))
                    .sorted(Comparator.comparing(Editor::displayName)).toList();
        }

        @Override
        public boolean rename(UUID actor, UUID editor, String displayName) {
            if (!names.containsKey(editor) || CLOSED.equals(editor)) {
                return false;
            }
            if (names.entrySet().stream().anyMatch(e -> !e.getKey().equals(editor) && e.getValue().equals(displayName))) {
                throw new DuplicateDisplayNameException();
            }
            names.put(editor, displayName);
            renames.add(List.of(actor, editor));
            return true;
        }
    }
}
