/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.validation;

import de.paladinsinn.torg.codex.domain.model.Article;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies {@link DomainModelValidator} against the Bean Validation constraints of a domain record.
 */
class DomainModelValidatorTest {

    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private ValidatorFactory factory;
    private DomainModelValidator validator;

    @BeforeEach
    void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = new DomainModelValidator(factory.getValidator());
    }

    @AfterEach
    void tearDown() {
        factory.close();
    }

    @Test
    void returnsTheSameInstanceForAValidModel() {
        Article article = new Article(ID, "Errata", null, null, null);

        assertThat(validator.validate(article)).isSameAs(article);
    }

    @Test
    void rejectsAModelViolatingItsConstraints() {
        Article article = new Article(ID, null, null, null, null);

        assertThatThrownBy(() -> validator.validate(article))
                .isInstanceOfSatisfying(ConstraintViolationException.class, e -> assertThat(e.getConstraintViolations())
                        .extracting(ConstraintViolation::getPropertyPath)
                        .extracting(Object::toString)
                        .containsExactly("name"));
    }
}
