/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import lombok.Getter;
import lombok.Setter;

/**
 * The data of the events of an operative (area {@code operative} of the event catalogue, ADR-065): the common fields
 * and the publishable fields name, public description, portrait, XP, and faction. The data never names the owner of
 * an operative; CEN does not declare the internal notes, the money, the cosm, the occupation, or the clearance, so
 * they are never read. A pseudonymised operative sends its pseudonym as name, and its flag tells the ingestion to remove
 * the former data. Without a consent, the source object keeps none of the publishable fields.
 */
@Getter
@Setter
public abstract class OperativeEvent extends DcisObjectEvent {
    /** The name of the operative, a game character, or its pseudonym. */
    private String name;
    /** The public description, or {@code null}. */
    private String description;
    /** The portrait in the DCIS, or {@code null}; for the editor only, never copied. */
    private String portraitUrl;
    /** The experience points. */
    private Integer xp;
    /** The slug of the faction. */
    private String faction;
    /** Whether the DCIS marks the operative as pseudonymised (ADR-041). */
    private boolean pseudonymized;
    /** Whether the handler consents to the naming in Core Earth News (ADR-041); a missing field means no consent. */
    private boolean newsConsent;
    /**
     * The version of the declaration that the handler confirmed, or {@code null} without a consent (ADR-041); it tells
     * whether the consent covers the processing by an AI service. A missing field means {@code null}.
     */
    private String newsConsentDeclaration;
}
