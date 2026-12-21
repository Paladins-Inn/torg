/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Spring Data repository of {@link ImageEntity}. */
public interface ImageEntityRepository extends JpaRepository<ImageEntity, UUID> {
}
