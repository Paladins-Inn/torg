/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/** The typed profile extensions (ADR-064): definitions, checks, edits by access, and visibility. */
class ProfileExtensionsTest {
    private static final ProfileAttributeDefinition COLOUR = new ProfileAttributeDefinition("colour",
            AttributeType.ENUM, List.of("red", "blue"), null, false, false, 10, AttributeAccess.PUBLIC,
            AttributeAccess.OWNER);
    private static final ProfileAttributeDefinition FACTION = new ProfileAttributeDefinition("faction",
            AttributeType.REFERENCE, null, "faction", true, false, 20, AttributeAccess.OWNER, AttributeAccess.ADMIN);
    private static final ProfileAttributeDefinition SECRET = new ProfileAttributeDefinition("secret",
            AttributeType.STRING, null, null, false, true, 4, AttributeAccess.ADMIN, AttributeAccess.OWNER);

    private final ProfileExtensions extensions = new ProfileExtensions(List.of(COLOUR, FACTION, SECRET));

    @Test
    void theDefinitionsAreKeptInOrder() {
        assertThat(extensions.definitions()).containsExactly(COLOUR, FACTION, SECRET);
        assertThat(extensions.definition("faction")).contains(FACTION);
        assertThat(extensions.definition("none")).isEmpty();
        assertThat(ProfileExtensions.NONE.definitions()).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> new ProfileExtensions(List.of(COLOUR, COLOUR)));
    }

    @Test
    void valuesFollowTheirTypes() {
        assertThat(extensions.violationsOf(Map.of("colour", "red", "faction", "f1", "secret", "abcd"))).isEmpty();
        assertThat(extensions.violationsOf(Map.of("colour", "green", "unknown", "x", "secret", "äää")))
                .extracting(Violation::code)
                .containsExactly(Violation.NOT_ALLOWED, Violation.LENGTH, Violation.UNKNOWN_ATTRIBUTE,
                        Violation.REQUIRED);
        assertThat(extensions.violationsOf(Map.of("faction", "x".repeat(21)))).extracting(Violation::code)
                .containsExactly(Violation.LENGTH);
    }

    @Test
    void editsApplyOnlyWhereTheEditorMayEdit() {
        Map<String, String> requested = new HashMap<>();
        requested.put("colour", " blue ");
        requested.put("faction", "f2");
        requested.put("secret", null);
        requested.put("free", " ");
        Map<String, String> stored = Map.of("colour", "red", "faction", "f1", "secret", "abcd", "free", "x");

        assertThat(extensions.merge(stored, requested, true, false))
                .containsExactlyInAnyOrderEntriesOf(Map.of("colour", "blue", "faction", "f1"));
        assertThat(extensions.merge(stored, Map.of("faction", "f2"), false, true)).containsEntry("faction", "f2");
    }

    @Test
    void readersSeeOnlyTheVisibleAttributes() {
        Map<String, String> stored = Map.of("colour", "red", "faction", "f1", "secret", "abcd", "free", "x");
        assertThat(extensions.visible(stored, false, false)).containsOnlyKeys("colour");
        assertThat(extensions.visible(stored, true, false)).containsOnlyKeys("colour", "faction");
        assertThat(extensions.visible(stored, false, true)).containsOnlyKeys("colour", "faction", "secret");
    }

    @Test
    void malformedDefinitionsStopTheStart() {
        assertThatIllegalArgumentException().isThrownBy(() -> definition("Bad", AttributeType.STRING, null, null, 10,
                false, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition(null, AttributeType.STRING, null, null, 10,
                false, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition("a", AttributeType.ENUM, List.of(), null, 10,
                false, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition("a", AttributeType.REFERENCE, null, " ", 10,
                false, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition("a", AttributeType.REFERENCE, null, null,
                10, false, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition("a", AttributeType.STRING, null, null, 0,
                false, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition("a", AttributeType.STRING, null, null, 2049,
                false, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition("a", AttributeType.STRING, null, null, 1401,
                true, AttributeAccess.OWNER));
        assertThatIllegalArgumentException().isThrownBy(() -> definition("a", AttributeType.STRING, null, null, 10,
                false, AttributeAccess.PUBLIC));
        assertThatNullPointerException().isThrownBy(() -> definition("a", null, null, null, 10, false,
                AttributeAccess.OWNER));
        assertThatNullPointerException().isThrownBy(() -> new ProfileAttributeDefinition("a", AttributeType.STRING,
                null, null, false, false, 10, null, AttributeAccess.OWNER));
        assertThatNullPointerException().isThrownBy(() -> definition("a", AttributeType.STRING, null, null, 10, false,
                null));
        assertThat(definition("a", AttributeType.ENUM, List.of("x"), null, 2048, false, AttributeAccess.ADMIN)
                .values()).containsExactly("x");
    }

    private static ProfileAttributeDefinition definition(final String name, final AttributeType type,
                                                         final List<String> values, final String reference,
                                                         final int maxLength, final boolean encrypted,
                                                         final AttributeAccess editableBy) {
        return new ProfileAttributeDefinition(name, type, values, reference, false, encrypted, maxLength,
                AttributeAccess.OWNER, editableBy);
    }
}
