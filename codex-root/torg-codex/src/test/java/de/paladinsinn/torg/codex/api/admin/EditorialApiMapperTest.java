/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import org.assertj.core.api.ThrowableAssert;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Strict parsing of admin API request bodies: every malformed part of a change or draft is reported as a safe issue
 * with its path, and nothing malformed reaches the shared rules.
 */
class EditorialApiMapperTest {
    private static final String A = "00000000-0000-0000-0000-00000000000a";
    private final EditorialApiMapper mapper = new EditorialApiMapperImpl();

    @Test
    void aMissingKindStaysMissing() {
        assertThat(mapper.kind(null)).isNull();
        assertThat(mapper.kind(EditorialCatalog.Kind.MARKDOWN)).isEqualTo("markdown");
    }

    @Test
    void aDraftWithAMalformedRecordAndWithoutChangeListsBothIssues() {
        assertIssues(() -> mapper.draft(Map.of("record", "not-a-uuid")),
                new EditorialCatalog.Issue("record", "type", "Expected a record UUID."),
                new EditorialCatalog.Issue("change", "required", "A change object is required."));
        assertIssues(() -> mapper.draft(Map.of("change", "text")),
                new EditorialCatalog.Issue("change", "required", "A change object is required."));
    }

    @Test
    void aValidDraftNamesItsRecordAndChange() {
        var draft = mapper.draft(Map.of("record", A, "change", Map.of("values", Map.of("name", "Fireball"))));

        assertThat(draft.record()).isEqualTo(UUID.fromString(A));
        assertThat(draft.change().values()).containsEntry("name", "Fireball");
    }

    @Test
    void valuesAndRelationshipsMustBeObjects() {
        assertIssues(() -> mapper.change(Map.of("values", "text")),
                new EditorialCatalog.Issue("values", "type", "Expected an object."));
        assertIssues(() -> mapper.draft(Map.of("change", Map.of("relationships", List.of()))),
                new EditorialCatalog.Issue("change.relationships", "type", "Expected an object."));
    }

    @Test
    void aRelationshipDeltaMustBeAnObjectWithAddAndRemoveOnly() {
        assertIssues(() -> mapper.change(Map.of("relationships", Map.of("lists", "text"))),
                new EditorialCatalog.Issue("relationships.lists", "type",
                        "Expected add and remove lists of record UUIDs."));
        assertIssues(() -> mapper.change(Map.of("relationships", Map.of("lists", Map.of("keep", List.of())))),
                new EditorialCatalog.Issue("relationships.lists", "type",
                        "Expected add and remove lists of record UUIDs."));
    }

    @Test
    void relationshipIdsMustBeAListOfDistinctUuids() {
        assertIssues(() -> mapper.change(Map.of("relationships", Map.of("lists", Map.of("add", A)))),
                new EditorialCatalog.Issue("relationships.lists", "type", "Expected a list of record UUIDs."));
        assertIssues(() -> mapper.change(Map.of("relationships", Map.of("lists", Map.of("add", List.of(A, "x"))))),
                new EditorialCatalog.Issue("relationships.lists", "type", "Expected a list of record UUIDs."));
        assertIssues(() -> mapper.change(Map.of("relationships", Map.of("lists", Map.of("remove", List.of(A, A))))),
                new EditorialCatalog.Issue("relationships.lists", "duplicate", "List every record only once."));
    }

    @Test
    void aValidDeltaBecomesTheUuidSets() {
        Map<String, Object> delta = new HashMap<>();
        delta.put("add", List.of(A));
        delta.put("remove", null);
        var change = mapper.change(Map.of("relationships", Map.of("lists", delta)));

        assertThat(change.relationships().get("lists").add()).containsExactly(UUID.fromString(A));
        assertThat(change.relationships().get("lists").remove()).isEmpty();
    }

    private static void assertIssues(ThrowableAssert.ThrowingCallable call, EditorialCatalog.Issue... issues) {
        assertThatThrownBy(call).isInstanceOfSatisfying(EditorialCatalogException.class, failure -> {
            assertThat(failure.reason()).isEqualTo(EditorialCatalogException.Reason.INVALID);
            assertThat(failure.issues()).containsExactly(issues);
        });
    }
}
