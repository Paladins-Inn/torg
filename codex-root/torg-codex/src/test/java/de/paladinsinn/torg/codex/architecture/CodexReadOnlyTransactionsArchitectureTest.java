/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * The catalog adapters only read (ADR-049): the class of each of them is annotated
 * {@code @Transactional(readOnly = true)}, so that a read outside a controller transaction takes the read-only pool as
 * well. The editorial adapters write and demarcate their transactions method by method. The routing itself is proven
 * once in {@code CodexReadOnlyRoutingIT}.
 */
class CodexReadOnlyTransactionsArchitectureTest {

    @Test
    void everyCatalogAdapterReadsInReadOnlyTransactions() {
        ArchitectureTestSupport.assertNoUnfrozenViolations(classes()
                .that().resideInAPackage("de.paladinsinn.torg.codex.data.adapter.out.persistence")
                .and().haveSimpleNameStartingWith("Jpa")
                .and().haveSimpleNameNotContaining("Editorial")
                .and().haveSimpleNameNotContaining("EntryTag")
                .should(beReadOnlyTransactional())
                .allowEmptyShould(false));
    }

    private static ArchCondition<JavaClass> beReadOnlyTransactional() {
        return new ArchCondition<>("be annotated with @Transactional(readOnly = true)") {
            @Override
            public void check(final JavaClass item, final ConditionEvents events) {
                boolean readOnly = item.tryGetAnnotationOfType(Transactional.class)
                        .map(Transactional::readOnly).orElse(false);
                events.add(new SimpleConditionEvent(item, readOnly,
                        item.getName() + (readOnly ? " is" : " is not") + " read-only transactional"));
            }
        };
    }
}
