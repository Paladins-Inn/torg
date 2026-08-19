/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;
import org.springframework.context.annotation.Import;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
/**
 * Enables the Torg Eternity Codex data layer: JPA entities, Spring Data
 * repositories, markup services, and all supporting components.
 *
 * <p>Add this annotation to a {@code @Configuration} or {@code @SpringBootApplication}
 * class to activate the full {@code de.paladinsinn.torg.codex.data} stack.</p>
 *
 * <pre>{@code
 * @SpringBootApplication
 * @EnableTorgData
 * public class MyApplication { ... }
 * }</pre>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(TorgDataConfiguration.class)
public @interface EnableTorgData {
}
