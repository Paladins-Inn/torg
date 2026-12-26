/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.securitytest;

import org.springframework.data.jpa.repository.JpaRepository;

/** A repository of the stand-in application. */
public interface SecurityProbeRepository extends JpaRepository<SecurityProbeEntity, Long> {
}
