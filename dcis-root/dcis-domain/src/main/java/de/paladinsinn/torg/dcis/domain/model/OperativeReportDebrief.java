/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.UUID;

/**
 * One operative of a report: the registration of the operative and, once the commander has written it, the debrief of
 * the operative (description and success). A report holds at most one entry per operative, so two entries are equal
 * when they name the same operative. The report that holds the entry is its owner.
 *
 * <p>The owner (handler) of the operative and the commander of the report each consent to the registration; it is
 * confirmed when both consented, or when a judge or an admin confirms it. An entry without consent data counts as
 * registered by the owner: the owner consent is given, the commander consent is missing.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "operative")
@ToString(of = {"operative", "status", "success"})
public class OperativeReportDebrief {
    /** The id of the operative. */
    private final UUID operative;
    /** The status of the registration. */
    @Builder.Default
    private final ParticipationStatus status = ParticipationStatus.TENTATIVE;
    /** Whether the owner (handler) of the operative consented. */
    @Builder.Default
    private final boolean ownerConsent = true;
    /** Whether the commander of the report consented. */
    @Builder.Default
    private final boolean commanderConsent = false;
    /** A short description of the performance of the operative; {@code null} until the commander writes it. */
    private final String description;
    /** The success level of the operative; {@code null} until the commander writes it. */
    private final ReportSuccess success;

    /**
     * @param operative the id of the operative.
     * @return a new, tentative registration of the operative without debrief.
     */
    public static OperativeReportDebrief tentative(final UUID operative) {
        return OperativeReportDebrief.builder().operative(operative).build();
    }

    /**
     * @param operative        the id of the operative.
     * @param ownerConsent     whether the owner consents with the registration.
     * @param commanderConsent whether the commander consents with the registration.
     * @return a new registration without debrief; confirmed if both consented, tentative otherwise.
     */
    public static OperativeReportDebrief registered(
            final UUID operative, final boolean ownerConsent, final boolean commanderConsent) {
        return OperativeReportDebrief.builder().operative(operative)
                .ownerConsent(ownerConsent).commanderConsent(commanderConsent)
                .status(ownerConsent && commanderConsent ? ParticipationStatus.CONFIRMED : ParticipationStatus.TENTATIVE)
                .build();
    }

    /**
     * Adds consents; a consent given before stays, and so does the debrief.
     *
     * @param owner     whether the owner consents now.
     * @param commander whether the commander consents now.
     * @return a copy of this entry with the consents; confirmed if both sides consented.
     */
    public OperativeReportDebrief withConsent(final boolean owner, final boolean commander) {
        boolean ownerNow = ownerConsent || owner;
        boolean commanderNow = commanderConsent || commander;
        return toBuilder().ownerConsent(ownerNow).commanderConsent(commanderNow)
                .status(ownerNow && commanderNow ? ParticipationStatus.CONFIRMED : ParticipationStatus.TENTATIVE)
                .build();
    }

    /**
     * @return a confirmed copy of this entry with both consents: the confirmation of a judge or an admin.
     */
    public OperativeReportDebrief confirmed() {
        return withConsent(true, true);
    }

    /**
     * The registration becomes tentative again and needs the commander anew, for example after a change of the faction
     * of the report; the consent of the owner and the debrief stay.
     *
     * @return a tentative copy of this entry without the commander consent.
     */
    public OperativeReportDebrief withoutCommanderConsent() {
        return toBuilder().status(ParticipationStatus.TENTATIVE).commanderConsent(false).build();
    }

    /**
     * A decline takes back both consents, so a consent given before can never complete a later confirmation.
     *
     * @return a declined copy of this entry without consents.
     */
    public OperativeReportDebrief declined() {
        return toBuilder().status(ParticipationStatus.DECLINED).ownerConsent(false).commanderConsent(false).build();
    }

    /**
     * Sets the status only and keeps the consents, so the result may contradict them. It rebuilds a stored state, for
     * example in tests; the use cases MUST change a registration through {@code registered}, {@code withConsent},
     * {@code confirmed}, {@code declined}, or {@code withoutCommanderConsent}, which keep status and consents in line.
     *
     * @param status the new status.
     * @return a copy of this entry with the status.
     */
    public OperativeReportDebrief withStatus(final ParticipationStatus status) {
        return toBuilder().status(status).build();
    }

    /**
     * @param description the description of the performance.
     * @param success     the success level.
     * @return a copy of this entry with the debrief.
     */
    public OperativeReportDebrief withDebrief(final String description, final ReportSuccess success) {
        return toBuilder().description(description).success(success).build();
    }
}
