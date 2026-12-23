/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * Reading is the default of the persistence adapters (ADR-049): the class of every JPA adapter is annotated
 * {@code @Transactional(readOnly = true)}, so that its reads take the read-only pool. A method that writes carries its
 * own {@code @Transactional}. The routing itself is proven once in {@code DcisReadOnlyRoutingIT}.
 */
class DcisReadOnlyTransactionsArchitectureTest {
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("de.paladinsinn.torg.dcis.data.adapter.out.persistence");

    @Test
    void everyJpaAdapterReadsInReadOnlyTransactions() {
        classes().that().haveSimpleNameStartingWith("Jpa").and().haveSimpleNameEndingWith("Adapter")
                .should(beReadOnlyTransactional())
                .allowEmptyShould(false)
                .check(CLASSES);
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
