/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

/**
 * Framework-independent domain representation of a DriveThruRPG product as needed by the
 * catalog. Deliberately carries only the fields the domain/application layers use, decoupled
 * from the wire/HTTP DTO shape.
 *
 * @param id the DriveThruRPG product identifier
 * @param name the product name
 * @param coverUrl the URL of the product cover image
 */
public record CatalogProduct(int id, String name, String coverUrl) {
}
