/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.persistence;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * JPA entity of the table {@code torg_system_information} with its texts in {@code torg_system_information_text}
 * (ADR-059). The table lives in the schema of the application that includes the changelog.
 */
@Entity
@Table(name = "torg_system_information")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class SystemInformationEntity {
    private static final int STATUS_LENGTH = 16;
    private static final int LANGUAGE_LENGTH = 8;
    private static final int TEXT_LENGTH = 5000;
    private static final int AUTHOR_LENGTH = 200;

    @Id
    @EqualsAndHashCode.Include
    private UUID id;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_system_information_text",
            joinColumns = @JoinColumn(name = "system_information_id"))
    @MapKeyColumn(name = "language", length = LANGUAGE_LENGTH)
    @Column(name = "text", length = TEXT_LENGTH, nullable = false)
    private Map<String, String> texts = new LinkedHashMap<>();

    @Column(name = "starts_at")
    private OffsetDateTime start;

    @Column(name = "ends_at")
    private OffsetDateTime end;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = STATUS_LENGTH)
    private SystemInformationStatus status;

    @Column(name = "created", nullable = false)
    private OffsetDateTime created;

    @Column(name = "modified", nullable = false)
    private OffsetDateTime modified;

    @Column(name = "archived")
    private OffsetDateTime archived;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "author", length = AUTHOR_LENGTH)
    private String author;
}
