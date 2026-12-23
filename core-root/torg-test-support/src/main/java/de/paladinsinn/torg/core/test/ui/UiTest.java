/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import org.junit.jupiter.api.Tag;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a test class that drives a browser (ADR-058).
 *
 * <p>Every browser test carries it. The tag {@code ui} lets {@code -Dtorg.ui-tests.skip=true} exclude these tests from
 * Surefire and Failsafe in a quick local build. Without the property, a UI test runs and fails when its browser cannot
 * start. A test class that mixes browser tests with plain tests puts the browser tests into a {@code @Nested} class
 * with this annotation.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Tag("ui")
public @interface UiTest {
}
