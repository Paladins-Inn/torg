/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import java.util.List;
import java.util.Optional;

/**
 * The result of parsing a form input: either the value or the errors, each bound to a part of the input, so the
 * application can show them at its form fields.
 *
 * @param <T> the type of the value.
 */
public sealed interface FormResult<T> {
    /**
     * @param value the value.
     * @param <T>   the type of the value.
     * @return a valid result.
     */
    static <T> FormResult<T> valid(T value) {
        return new Valid<>(value);
    }

    /**
     * @param errors the errors; at least one.
     * @param <T>    the type of the value.
     * @return an invalid result.
     */
    static <T> FormResult<T> invalid(List<TimeInputError> errors) {
        return new Invalid<>(errors);
    }

    /** @return {@code true} if the input is valid. */
    boolean isValid();

    /** @return the value; empty if the input is invalid. */
    Optional<T> value();

    /** @return the errors; empty if the input is valid. */
    List<TimeInputError> errors();

    /**
     * A valid input.
     *
     * @param result the value.
     * @param <T>    the type of the value.
     */
    record Valid<T>(T result) implements FormResult<T> {
        @Override
        public boolean isValid() {
            return true;
        }

        @Override
        public Optional<T> value() {
            return Optional.ofNullable(result);
        }

        @Override
        public List<TimeInputError> errors() {
            return List.of();
        }
    }

    /**
     * An invalid input.
     *
     * @param failures the errors in the order of the input parts.
     * @param <T>      the type of the value.
     */
    record Invalid<T>(List<TimeInputError> failures) implements FormResult<T> {
        /**
         * @param failures the errors; at least one.
         * @throws IllegalArgumentException if there is no error.
         */
        public Invalid {
            if (failures == null || failures.isEmpty()) {
                throw new IllegalArgumentException("An invalid input needs at least one error");
            }
            failures = List.copyOf(failures);
        }

        @Override
        public boolean isValid() {
            return false;
        }

        @Override
        public Optional<T> value() {
            return Optional.empty();
        }

        @Override
        public List<TimeInputError> errors() {
            return failures;
        }
    }
}
