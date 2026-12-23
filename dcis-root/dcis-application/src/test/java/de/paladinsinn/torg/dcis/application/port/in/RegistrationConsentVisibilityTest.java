/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The matrix of the mutual approval of registrations (two consents): who confirms and who declines a registration of a
 * briefing or a report, by the consents it has and by the caller. Across factions the same rule applies; the services
 * ask for the acknowledgement of the mismatch.
 */
class RegistrationConsentVisibilityTest {
    private static final UUID OWNER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID COMMANDER_PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
    private static final UUID OPERATIVE = UUID.fromString("00000000-0000-4000-8000-0000000000d1");

    private static final Map<String, OperativeCaller> CALLERS = Map.of(
            "owner", new OperativeCaller("test-player-a", Set.of("HANDLER"), OWNER_PROFILE),
            "commander", new OperativeCaller("test-commander", Set.of("COMMANDER"), COMMANDER_PROFILE),
            "other-handler", new OperativeCaller("test-player-b", Set.of("HANDLER"),
                    UUID.fromString("00000000-0000-4000-8000-0000000000a2")),
            "judge", new OperativeCaller("test-judge", Set.of("JUDGE"),
                    UUID.fromString("00000000-0000-4000-8000-0000000000e2")),
            "orga", new OperativeCaller("test-orga", Set.of("ORGA"),
                    UUID.fromString("00000000-0000-4000-8000-0000000000e1")),
            "admin", new OperativeCaller("test-admin", Set.of("ADMIN"),
                    UUID.fromString("00000000-0000-4000-8000-0000000000e3")),
            "anonymous", OperativeCaller.anonymous());

    private static final Briefing BRIEFING = Briefing.builder().id(UUID.randomUUID()).commander(COMMANDER_PROFILE)
            .build();
    private static final Report REPORT = Report.builder().id(UUID.randomUUID()).commander(COMMANDER_PROFILE).build();

    /**
     * Registrants: {@code owner} (owner consent), {@code legacy} (a row without consent data: registered by the owner),
     * {@code commander} (commander consent), {@code third-party} (no consent, for example registered by an orga), and
     * {@code both} (the commander registered an own operative, or both consented: confirmed), {@code declined} (a
     * decline takes back both consents), and {@code stale} (a declined row with a consent of the commander from before
     * the decline): only the commander, a judge, or an admin lift a decline. The owner of a declined row may still
     * decline it, because the consent of the owner is missing; the service treats a second decline as no change, and
     * the UI shows no decline control on a declined row.
     */
    @ParameterizedTest(name = "registered by {0}, caller {1}: confirm={2}, decline={3}")
    @CsvSource({
            "owner,       owner,         false, false",
            "owner,       commander,     true,  true",
            "owner,       other-handler, false, false",
            "owner,       judge,         true,  true",
            "owner,       orga,          false, false",
            "owner,       admin,         true,  true",
            "owner,       anonymous,     false, false",
            "legacy,      owner,         false, false",
            "legacy,      commander,     true,  true",
            "legacy,      other-handler, false, false",
            "legacy,      judge,         true,  true",
            "legacy,      orga,          false, false",
            "legacy,      admin,         true,  true",
            "legacy,      anonymous,     false, false",
            "commander,   owner,         true,  true",
            "commander,   commander,     false, true",
            "commander,   other-handler, false, false",
            "commander,   judge,         true,  true",
            "commander,   orga,          false, false",
            "commander,   admin,         true,  true",
            "commander,   anonymous,     false, false",
            "third-party, owner,         true,  true",
            "third-party, commander,     true,  true",
            "third-party, other-handler, false, false",
            "third-party, judge,         true,  true",
            "third-party, orga,          false, false",
            "third-party, admin,         true,  true",
            "third-party, anonymous,     false, false",
            "both,        owner,         false, false",
            "both,        commander,     false, true",
            "both,        other-handler, false, false",
            "both,        judge,         true,  true",
            "both,        orga,          false, false",
            "both,        admin,         true,  true",
            "both,        anonymous,     false, false",
            "declined,    owner,         false, true",
            "declined,    commander,     true,  true",
            "declined,    other-handler, false, false",
            "declined,    judge,         true,  true",
            "declined,    orga,          false, false",
            "declined,    admin,         true,  true",
            "declined,    anonymous,     false, false",
            "stale,       owner,         false, true",
            "stale,       commander,     true,  true"
    })
    void theOtherSideOrAJudgeOrAnAdminConfirms(final String registrant, final String callerName,
                                               final boolean confirms, final boolean declines) {
        OperativeCaller caller = CALLERS.get(callerName);
        boolean owns = caller.owns(OWNER_PROFILE);
        OperativeParticipant participant = participant(registrant);
        OperativeReportDebrief member = member(registrant);

        assertThat(BriefingVisibility.canConfirm(BRIEFING, participant, owns, caller)).as("confirm briefing")
                .isEqualTo(confirms);
        assertThat(BriefingVisibility.canDecline(BRIEFING, participant, owns, caller)).as("decline briefing")
                .isEqualTo(declines);
        assertThat(ReportVisibility.canConfirm(REPORT, member, owns, caller)).as("confirm report")
                .isEqualTo(confirms);
        assertThat(ReportVisibility.canDecline(REPORT, member, owns, caller)).as("decline report")
                .isEqualTo(declines);
    }

    @Test
    void onlyJudgesAndAdminsConfirmAlways() {
        assertThat(BriefingVisibility.CONFIRMING_ROLES).containsExactlyInAnyOrder("JUDGE", "ADMIN");
        assertThat(BriefingVisibility.confirmsAlways(CALLERS.get("judge"))).isTrue();
        assertThat(BriefingVisibility.confirmsAlways(CALLERS.get("admin"))).isTrue();
        assertThat(BriefingVisibility.confirmsAlways(CALLERS.get("orga"))).isFalse();
        assertThat(BriefingVisibility.confirmsAlways(CALLERS.get("commander"))).isFalse();
        assertThat(BriefingVisibility.confirmsAlways(CALLERS.get("anonymous"))).isFalse();
    }

    private static OperativeParticipant participant(final String registrant) {
        return switch (registrant) {
            case "owner" -> OperativeParticipant.registered(OPERATIVE, true, false);
            case "legacy" -> OperativeParticipant.tentative(OPERATIVE);
            case "commander" -> OperativeParticipant.registered(OPERATIVE, false, true);
            case "third-party" -> OperativeParticipant.registered(OPERATIVE, false, false);
            case "declined" -> OperativeParticipant.registered(OPERATIVE, true, true).declined();
            case "stale" -> OperativeParticipant.registered(OPERATIVE, false, true)
                    .withStatus(ParticipationStatus.DECLINED);
            default -> OperativeParticipant.registered(OPERATIVE, true, true);
        };
    }

    private static OperativeReportDebrief member(final String registrant) {
        return switch (registrant) {
            case "owner" -> OperativeReportDebrief.registered(OPERATIVE, true, false);
            case "legacy" -> OperativeReportDebrief.tentative(OPERATIVE);
            case "commander" -> OperativeReportDebrief.registered(OPERATIVE, false, true);
            case "third-party" -> OperativeReportDebrief.registered(OPERATIVE, false, false);
            case "declined" -> OperativeReportDebrief.registered(OPERATIVE, true, true).declined();
            case "stale" -> OperativeReportDebrief.registered(OPERATIVE, false, true)
                    .withStatus(ParticipationStatus.DECLINED);
            default -> OperativeReportDebrief.registered(OPERATIVE, true, true);
        };
    }
}
