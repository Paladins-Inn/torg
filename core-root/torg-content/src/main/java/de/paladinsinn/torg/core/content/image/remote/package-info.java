/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * Outbound adapter of {@code RemoteImageImport} that downloads images from other websites once, guarded against
 * server-side request forgery (ADR-042). It needs Apache HttpClient 5, an optional dependency of {@code torg-content},
 * and the property {@code torg.images.remote-import.enabled}.
 */
package de.paladinsinn.torg.core.content.image.remote;
