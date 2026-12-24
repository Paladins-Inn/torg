/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.persistence;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Spring Data repository of {@link SystemInformationEntity}. */
public interface SystemInformationEntityRepository extends JpaRepository<SystemInformationEntity, UUID> {
    /** @return the message with the state; the database allows one current message at most. */
    Optional<SystemInformationEntity> findFirstByStatus(SystemInformationStatus status);

    /** @return one page of the messages with the state, in the order of the page request. */
    Page<SystemInformationEntity> findByStatus(SystemInformationStatus status, Pageable pageable);
}
