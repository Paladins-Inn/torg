/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;

/**
 * Enables all DriveThruRPG integration beans (client, security, services).
 *
 * <p>Add this annotation to a {@code @Configuration} or {@code @SpringBootApplication}
 * class to activate the full {@code de.paladinsinn.drivethru} component tree.</p>
 *
 * <pre>{@code
 * @SpringBootApplication
 * @EnableDrivethruRPG
 * public class MyApplication { ... }
 * }</pre>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import({
    DriveThruSecurityConfig.class,
    DriveThruAuthenticationProvider.class,
    DriveThruUserService.class
})
public @interface EnableDrivethruRPGSecurity {}
