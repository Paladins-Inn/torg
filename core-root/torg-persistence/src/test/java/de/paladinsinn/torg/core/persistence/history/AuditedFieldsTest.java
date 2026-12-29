/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import jakarta.persistence.Id;
import jakarta.persistence.Version;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.envers.RevisionType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Which fields of an entity count as audited, and how their values become types of the JDK (ADR-066). */
class AuditedFieldsTest {
    @Test
    void theIdTheVersionConstantsAndExcludedFieldsAreNotCompared() {
        assertThat(AuditedFields.of(Sample.class)).extracting(Field::getName).containsExactly("name", "status");
    }

    @Test
    void anEmptyValueIsNull() {
        assertThat(AuditedFields.plain(null)).isNull();
        assertThat(AuditedFields.plain(Map.of())).isNull();
        assertThat(AuditedFields.plain(List.of())).isNull();
        assertThat(AuditedFields.plain(Set.of())).isNull();
        assertThat(AuditedFields.read(AuditedFields.of(Sample.class).getFirst(), null)).isNull();
    }

    @Test
    void valuesInsideAMapOrAListAreTurnedAsWell() {
        assertThat(AuditedFields.plain(Map.of(ChangeKind.CREATED, ChangeKind.REMOVED)))
                .isEqualTo(Map.of("CREATED", "REMOVED"));
        assertThat(AuditedFields.plain(Arrays.asList(ChangeKind.CHANGED, null)))
                .isEqualTo(Arrays.asList("CHANGED", null));
        assertThat(AuditedFields.plain(Collections.singleton(null))).isEqualTo(Collections.singletonList(null));
    }

    @Test
    void everyTypeOfARevisionHasAKind() {
        assertThat(RevisionType.values()).extracting(ChangeKind::of)
                .containsExactly(ChangeKind.CREATED, ChangeKind.CHANGED, ChangeKind.REMOVED);
    }

    @SuppressWarnings("unused")
    private static class Base {
        private String technical;
        @Audited
        private String status;
    }

    @Audited
    @SuppressWarnings("unused")
    private static class Sample extends Base {
        private static final String CONSTANT = "x";
        @Id
        private Long id;
        @Version
        private Integer version;
        @NotAudited
        private String secret;
        private String name;
    }
}
