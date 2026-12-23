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
 * The registration of an operative for a briefing: the operative, the status of its participation, and the consents of
 * the two sides. The owner (handler) of the operative and the commander of the briefing each consent; the registration
 * is confirmed when both consented, or when a judge or an admin confirms it. A briefing holds at most one registration
 * per operative, so two registrations are equal when they name the same operative.
 *
 * <p>A registration without consent data counts as registered by the owner: the owner consent is given, the commander
 * consent is missing. The status decides whether the operative takes part; the consents only tell who still has to
 * agree.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "operative")
@ToString
public class OperativeParticipant {
    /** The id of the operative. */
    private final UUID operative;
    /** The status of the participation. */
    @Builder.Default
    private final ParticipationStatus status = ParticipationStatus.TENTATIVE;
    /** Whether the owner (handler) of the operative consented. */
    @Builder.Default
    private final boolean ownerConsent = true;
    /** Whether the commander of the briefing consented. */
    @Builder.Default
    private final boolean commanderConsent = false;

    /**
     * @param operative the id of the operative.
     * @return a new, tentative registration of the operative by its owner: the owner consent is given.
     */
    public static OperativeParticipant tentative(final UUID operative) {
        return OperativeParticipant.builder().operative(operative).build();
    }

    /**
     * @param operative        the id of the operative.
     * @param ownerConsent     whether the owner consents with the registration.
     * @param commanderConsent whether the commander consents with the registration.
     * @return a new registration; confirmed if both consented, tentative otherwise.
     */
    public static OperativeParticipant registered(
            final UUID operative, final boolean ownerConsent, final boolean commanderConsent) {
        return OperativeParticipant.builder().operative(operative)
                .ownerConsent(ownerConsent).commanderConsent(commanderConsent)
                .status(ownerConsent && commanderConsent ? ParticipationStatus.CONFIRMED : ParticipationStatus.TENTATIVE)
                .build();
    }

    /**
     * Adds consents; a consent given before stays.
     *
     * @param owner     whether the owner consents now.
     * @param commander whether the commander consents now.
     * @return a copy of this registration with the consents; confirmed if both sides consented.
     */
    public OperativeParticipant withConsent(final boolean owner, final boolean commander) {
        return registered(operative, ownerConsent || owner, commanderConsent || commander);
    }

    /**
     * @return a confirmed copy of this registration with both consents: the confirmation of a judge or an admin.
     */
    public OperativeParticipant confirmed() {
        return registered(operative, true, true);
    }

    /**
     * The registration becomes tentative again and needs the commander anew, for example after a change of the faction
     * of the briefing; the consent of the owner stays.
     *
     * @return a tentative copy of this registration without the commander consent.
     */
    public OperativeParticipant withoutCommanderConsent() {
        return toBuilder().status(ParticipationStatus.TENTATIVE).commanderConsent(false).build();
    }

    /**
     * A decline takes back both consents, so a consent given before can never complete a later confirmation.
     *
     * @return a declined copy of this registration without consents.
     */
    public OperativeParticipant declined() {
        return toBuilder().status(ParticipationStatus.DECLINED).ownerConsent(false).commanderConsent(false).build();
    }

    /**
     * Sets the status only and keeps the consents, so the result may contradict them. It rebuilds a stored state, for
     * example in tests; the use cases MUST change a registration through {@code registered}, {@code withConsent},
     * {@code confirmed}, {@code declined}, or {@code withoutCommanderConsent}, which keep status and consents in line.
     *
     * @param status the new status.
     * @return a copy of this registration with the status.
     */
    public OperativeParticipant withStatus(final ParticipationStatus status) {
        return toBuilder().status(status).build();
    }
}
