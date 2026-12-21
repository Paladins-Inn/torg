/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks the operations of a controller as open to anonymous readers that <em>may</em> send a DriveThruRPG API key.
 *
 * <p>The OpenAPI document gets two alternative security requirements: the empty one (no key), which the
 * customizer in {@link OpenApiSecurityConfiguration} adds, and
 * {@link OpenApiSecurityConfiguration#DRIVE_THRU_API_KEY}. OpenAPI reads alternatives as "or", so the key is
 * optional, and Swagger UI sends the request without a key until the reader authorises.
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@SecurityRequirement(name = OpenApiSecurityConfiguration.DRIVE_THRU_API_KEY)
public @interface OptionalDriveThruApiKey {
}
