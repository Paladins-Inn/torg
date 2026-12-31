/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The data of the published events of the DCIS, one record per area, as the event catalogue lists them (ADR-003):
 * the full state of the object after the change. The records carry no credentials and no contact data, and no field
 * of the history (actor, text of the user, entries). Sets are written as sorted lists, so equal states give equal
 * data.
 *
 * @author klenkes74
 * @since 4.1.0
 */
public final class EventData {
    private EventData() {
    }

    private static List<String> sorted(final Collection<String> values) {
        return values.stream().sorted().toList();
    }

    /**
     * The data of a note to operatives ({@code note-to-operatives}).
     *
     * @param id           the id of the note; also {@code ce-subject}.
     * @param version      the version for optimistic locking.
     * @param created      the time of creation.
     * @param modified     the time of the last change, or {@code null}.
     * @param deleted      the time of deletion, or {@code null}.
     * @param name         the name.
     * @param factions     the slugs of the factions involved.
     * @param description  the rumour.
     * @param internalNote the internal note for {@code ORGA}, {@code JUDGE}, and {@code ADMIN}, or {@code null}.
     * @param publishDate  the time the note is published to the handlers.
     * @param start        the start of the validity.
     * @param period       the validity, starting at {@code start}.
     * @param imageUrl     the title image, or {@code null}.
     * @param ced          the Core Earth Date (CED), a day without a time zone, or {@code null}.
     */
    public record NoteToOperativesData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                                       OffsetDateTime deleted, String name, List<String> factions,
                                       String description, String internalNote, OffsetDateTime publishDate,
                                       OffsetDateTime start, Period period, String imageUrl, LocalDate ced) {
        /**
         * @param note the note after the change.
         * @return the data of the note.
         */
        public static NoteToOperativesData of(final NoteToOperatives note) {
            return new NoteToOperativesData(note.getId(), note.getVersion(), note.getCreated(), note.getModified(),
                    note.getDeleted(), note.getName(), sorted(note.getFactions()), note.getDescription(),
                    note.getInternalNote(), note.getPublishDate(), note.getStart(), note.getPeriod(),
                    note.getImageUrl(), note.getCed());
        }
    }

    /**
     * The data of an operative ({@code operative}): its public state, its game data, and the id of the user profile of
     * its owner. The name, the identity (issuer and subject), and the contact data of the owner are never part of it; a
     * deleted operative carries its pseudonymized state and keeps its owner, so only {@code pseudonymized} tells the
     * pseudonymization, never a missing owner (ADR-041).
     *
     * @param id            the id of the operative; also {@code ce-subject}.
     * @param version       the version for optimistic locking.
     * @param created       the time of creation.
     * @param modified      the time of the last change, or {@code null}.
     * @param deleted       the time of the retirement, or {@code null}.
     * @param faction       the slug of the faction.
     * @param owner         the id of the user profile of the owner, or {@code null} for an operative of the
     *                      organisation, for example after the purge of the profile of its owner.
     * @param name          the name, or the pseudonym of a pseudonymized operative.
     * @param cosm          the slug of the cosm of origin.
     * @param occupation    the occupation, or {@code null}.
     * @param portraitUrl   the portrait, or {@code null}.
     * @param xp            the XP.
     * @param clearance     the clearance derived from the XP.
     * @param money         the money.
     * @param description   the public description, or {@code null}.
     * @param notes         the internal notes of the Delphi Council, or {@code null}.
     * @param pseudonymized whether the operative is pseudonymized.
     * @param newsConsent   whether the handler consents to the naming in Core Earth News (ADR-041); never the
     *                      evidence or the reason of an end.
     * @param newsConsentDeclaration the version of the declaration that the handler confirmed, or {@code null} without
     *                      a consent (ADR-041): the version tells the receivers what the consent covers, for example
     *                      the processing by an AI service from the version {@code 2026-12-31} on.
     */
    public record OperativeData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                                OffsetDateTime deleted, String faction, UUID owner, String name, String cosm,
                                String occupation, String portraitUrl, long xp, ClearanceLevel clearance, long money,
                                String description, String notes, boolean pseudonymized,
                                boolean newsConsent, String newsConsentDeclaration) {
        /**
         * @param operative the operative after the change.
         * @return the data of the operative.
         */
        public static OperativeData of(final Operative operative) {
            return new OperativeData(operative.getId(), operative.getVersion(), operative.getCreated(),
                    operative.getModified(), operative.getDeleted(), operative.getFaction(), operative.getOwner(),
                    operative.getName(),
                    operative.getCosm(), operative.getOccupation(), operative.getPortraitUrl(), operative.getXp(),
                    operative.getClearance(), operative.getMoney(), operative.getDescription(), operative.getNotes(),
                    operative.isPseudonymized(), operative.hasNewsConsent(),
                    operative.hasNewsConsent() ? operative.getNewsConsent().declaration() : null);
        }
    }

    /**
     * The data of a mission ({@code mission}).
     *
     * @param id                         the id of the mission; also {@code ce-subject}.
     * @param version                    the version for optimistic locking.
     * @param created                    the time of creation.
     * @param modified                   the time of the last change, or {@code null}.
     * @param deleted                    the time of deletion, or {@code null}.
     * @param name                       the name.
     * @param description                the description.
     * @param factions                   the slugs of the factions.
     * @param start                      the start of the availability.
     * @param period                     the availability, starting at {@code start}.
     * @param published                  whether the mission is published.
     * @param driveThruUrl               the link to the product on DriveThruRPG, or {@code null}.
     * @param successCriteria            the criteria of a success.
     * @param goodSuccessCriteria        the criteria of a good success.
     * @param outstandingSuccessCriteria the criteria of an outstanding success.
     * @param imageUrl                   the title image, or {@code null}.
     * @param ced                        the Core Earth Date (CED), a day without a time zone, or {@code null}.
     */
    public record MissionData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                              OffsetDateTime deleted, String name, String description, List<String> factions,
                              OffsetDateTime start, Period period, boolean published, String driveThruUrl,
                              String successCriteria, String goodSuccessCriteria, String outstandingSuccessCriteria,
                              String imageUrl, LocalDate ced) {
        /**
         * @param mission the mission after the change.
         * @return the data of the mission.
         */
        public static MissionData of(final Mission mission) {
            return new MissionData(mission.getId(), mission.getVersion(), mission.getCreated(), mission.getModified(),
                    mission.getDeleted(), mission.getName(), mission.getDescription(), sorted(mission.getFactions()),
                    mission.getStart(), mission.getPeriod(), mission.isPublished(), mission.getDriveThruUrl(),
                    mission.getSuccessCriteria(), mission.getGoodSuccessCriteria(),
                    mission.getOutstandingSuccessCriteria(), mission.getImageUrl(), mission.getCed());
        }
    }

    /**
     * An award of the rating of a decision point.
     *
     * @param faction      the slug of the faction.
     * @param xp           the XP of the rating.
     * @param balanceAfter the balance of the faction after the booking.
     */
    public record AwardData(String faction, int xp, int balanceAfter) {
        static AwardData of(final FactionAward award) {
            return new AwardData(award.faction(), award.xp(), award.balanceAfter());
        }
    }

    /**
     * The data of the campaign ({@code campaign}).
     *
     * @param id               the id of the campaign; also {@code ce-subject}.
     * @param version          the version for optimistic locking.
     * @param created          the time of creation.
     * @param modified         the time of the last change, or {@code null}.
     * @param deleted          the time of deletion, or {@code null}.
     * @param slug             the slug.
     * @param name             the name.
     * @param shortDescription the short description, or {@code null}.
     * @param ced              the current Core Earth Date, a day without a time zone.
     * @param heroFactions     the slugs of the factions of the heroes, sorted.
     * @param villainFactions  the slugs of the factions of the villains, sorted.
     */
    public record CampaignData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                               OffsetDateTime deleted, String slug, String name, String shortDescription, LocalDate ced,
                               List<String> heroFactions, List<String> villainFactions) {
        /**
         * @param campaign the campaign after the change.
         * @return the data of the campaign.
         */
        public static CampaignData of(final Campaign campaign) {
            return new CampaignData(campaign.getId(), campaign.getVersion(), campaign.getCreated(), campaign.getModified(),
                    campaign.getDeleted(), campaign.getSlug(), campaign.getName(), campaign.getShortDescription(),
                    campaign.getCed(), sorted(campaign.getHeroFactions()), sorted(campaign.getVillainFactions()));
        }
    }

    /**
     * The data of a decision point ({@code decision-point}).
     *
     * @param id               the id of the decision point; also {@code ce-subject}.
     * @param version          the version for optimistic locking.
     * @param created          the time of creation.
     * @param modified         the time of the last change, or {@code null}.
     * @param deleted          the time of deletion, or {@code null}.
     * @param name             the name.
     * @param shortDescription the short description.
     * @param longText         the long text.
     * @param image            the image of the shared image function, or {@code null}.
     * @param earliestStart    the earliest start.
     * @param target           the target date.
     * @param factions         the slugs of the factions.
     * @param rated            the time of the rating, or {@code null}.
     * @param awards           the awards of the rating.
     * @param ced              the Core Earth Date (CED), a day without a time zone, or {@code null}.
     */
    public record DecisionPointData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                                    OffsetDateTime deleted, String name, String shortDescription, String longText,
                                    UUID image, OffsetDateTime earliestStart, OffsetDateTime target,
                                    List<String> factions, OffsetDateTime rated, List<AwardData> awards, LocalDate ced) {
        /**
         * @param point the decision point after the change.
         * @return the data of the decision point.
         */
        public static DecisionPointData of(final DecisionPoint point) {
            List<AwardData> awards = point.getAwards().stream().map(AwardData::of)
                    .sorted(Comparator.comparing(AwardData::faction)).toList();
            return new DecisionPointData(point.getId(), point.getVersion(), point.getCreated(), point.getModified(),
                    point.getDeleted(), point.getName(), point.getShortDescription(), point.getLongText(),
                    point.getImage(), point.getEarliestStart(), point.getTarget(), sorted(point.getFactions()),
                    point.getRated(), awards, point.getCed());
        }
    }

    /**
     * A registration of an operative for a briefing.
     *
     * @param operative        the operative.
     * @param status           the status of the registration.
     * @param ownerConsent     whether the owner of the operative consented.
     * @param commanderConsent whether the commander consented.
     */
    public record RegistrationData(UUID operative, ParticipationStatus status, boolean ownerConsent,
                                   boolean commanderConsent) {
        static List<RegistrationData> of(final Set<OperativeParticipant> team) {
            return team.stream()
                    .map(member -> new RegistrationData(member.getOperative(), member.getStatus(),
                            member.isOwnerConsent(), member.isCommanderConsent()))
                    .sorted(Comparator.comparing(RegistrationData::operative)).toList();
        }
    }

    /**
     * The data of a briefing ({@code briefing}).
     *
     * @param id             the id of the briefing; also {@code ce-subject}.
     * @param version        the version for optimistic locking.
     * @param created        the time of creation.
     * @param modified       the time of the last change, or {@code null}.
     * @param deleted        the time of deletion, or {@code null}.
     * @param mission        the mission.
     * @param faction        the slug of the faction.
     * @param commander      the user profile of the commander.
     * @param commanderName  the name of the commander.
     * @param date           the date of the game.
     * @param timeZone       the time zone of the game.
     * @param location       the location.
     * @param maxOperatives  the number of places.
     * @param reservedPlaces the number of reserved places.
     * @param team           the registrations.
     * @param ced            the Core Earth Date (CED), a day without a time zone, or {@code null}.
     */
    public record BriefingData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                               OffsetDateTime deleted, UUID mission, String faction, UUID commander,
                               String commanderName, OffsetDateTime date, String timeZone, String location,
                               int maxOperatives, int reservedPlaces, List<RegistrationData> team, LocalDate ced) {
        /**
         * @param briefing the briefing after the change.
         * @return the data of the briefing.
         */
        public static BriefingData of(final Briefing briefing) {
            return new BriefingData(briefing.getId(), briefing.getVersion(), briefing.getCreated(),
                    briefing.getModified(), briefing.getDeleted(), briefing.getMission(), briefing.getFaction(),
                    briefing.getCommander(), briefing.getCommanderName(), briefing.getDate(), briefing.getTimeZone(),
                    briefing.getLocation(), briefing.getMaxOperatives(), briefing.getReservedPlaces(),
                    RegistrationData.of(briefing.getTeam()), briefing.getCed());
        }
    }

    /**
     * The personal debrief of an operative.
     *
     * @param operative   the operative.
     * @param description the description.
     * @param success     the outcome.
     */
    public record PersonalDebriefData(UUID operative, String description, OutcomeLevel success) {
        static List<PersonalDebriefData> of(final Set<OperativeDebrief> team) {
            return team.stream()
                    .map(member -> new PersonalDebriefData(member.getOperative(), member.getDescription(),
                            member.getSuccess()))
                    .sorted(Comparator.comparing(PersonalDebriefData::operative)).toList();
        }
    }

    /**
     * The data of a debrief ({@code debrief}).
     *
     * @param id          the id of the debrief; also {@code ce-subject}.
     * @param version     the version for optimistic locking.
     * @param created     the time of creation.
     * @param modified    the time of the last change, or {@code null}.
     * @param deleted     the time of deletion, or {@code null}.
     * @param briefing    the briefing.
     * @param success     the outcome.
     * @param description the description.
     * @param team        the personal debriefs.
     * @param ced         the Core Earth Date (CED), a day without a time zone, or {@code null}.
     */
    public record DebriefData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                              OffsetDateTime deleted, UUID briefing, OutcomeLevel success, String description,
                              List<PersonalDebriefData> team, LocalDate ced) {
        /**
         * @param debrief the debrief after the change.
         * @return the data of the debrief.
         */
        public static DebriefData of(final Debrief debrief) {
            return new DebriefData(debrief.getId(), debrief.getVersion(), debrief.getCreated(), debrief.getModified(),
                    debrief.getDeleted(), debrief.getBriefing(), debrief.getSuccess(), debrief.getDescription(),
                    PersonalDebriefData.of(debrief.getTeam()), debrief.getCed());
        }
    }

    /**
     * A registration of an operative for a report with its personal debrief.
     *
     * @param operative        the operative.
     * @param status           the status of the registration.
     * @param ownerConsent     whether the owner of the operative consented.
     * @param commanderConsent whether the commander consented.
     * @param description      the personal debrief, or {@code null}.
     * @param success          the personal outcome, or {@code null}.
     */
    public record ReportMemberData(UUID operative, ParticipationStatus status, boolean ownerConsent,
                                   boolean commanderConsent, String description, OutcomeLevel success) {
        static List<ReportMemberData> of(final Set<OperativeReportDebrief> team) {
            return team.stream()
                    .map(member -> new ReportMemberData(member.getOperative(), member.getStatus(),
                            member.isOwnerConsent(), member.isCommanderConsent(), member.getDescription(),
                            member.getSuccess()))
                    .sorted(Comparator.comparing(ReportMemberData::operative)).toList();
        }
    }

    /**
     * The data of a report ({@code report}).
     *
     * @param id            the id of the report; also {@code ce-subject}.
     * @param version       the version for optimistic locking.
     * @param created       the time of creation.
     * @param modified      the time of the last change, or {@code null}.
     * @param deleted       the time of deletion, or {@code null}.
     * @param name          the name.
     * @param commander     the user profile of the commander.
     * @param commanderName the name of the commander.
     * @param faction       the slug of the faction.
     * @param note          the note to operatives that the report answers.
     * @param date          the date of the game.
     * @param success       the outcome.
     * @param imageUrl      the title image, or {@code null}.
     * @param team          the registrations with their personal debriefs.
     * @param ced           the Core Earth Date (CED), a day without a time zone, or {@code null}.
     */
    public record ReportData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                             OffsetDateTime deleted, String name, UUID commander, String commanderName,
                             String faction, UUID note, OffsetDateTime date, OutcomeLevel success, String imageUrl,
                             List<ReportMemberData> team, LocalDate ced) {
        /**
         * @param report the report after the change.
         * @return the data of the report.
         */
        public static ReportData of(final Report report) {
            return new ReportData(report.getId(), report.getVersion(), report.getCreated(), report.getModified(),
                    report.getDeleted(), report.getName(), report.getCommander(), report.getCommanderName(),
                    report.getFaction(), report.getNote(), report.getDate(), report.getSuccess(),
                    report.getImageUrl(), ReportMemberData.of(report.getTeam()), report.getCed());
        }
    }

    /**
     * The subject of an arbitration.
     *
     * @param type   the type of the subject.
     * @param id     the id of the subject.
     * @param first  the first user profile of a blocklist entry, or {@code null}.
     * @param second the second user profile of a blocklist entry, or {@code null}.
     */
    public record SubjectData(ArbitrationSubjectType type, UUID id, UUID first, UUID second) {
    }

    /**
     * A party of an arbitration.
     *
     * @param profile the user profile of the party.
     * @param name    the name of the party.
     * @param role    the role of the party.
     */
    public record PartyData(UUID profile, String name, ArbitrationPartyRole role) {
        static List<PartyData> of(final Set<ArbitrationParty> parties) {
            return parties.stream()
                    .map(party -> new PartyData(party.getProfile(), party.getName(), party.getRole()))
                    .sorted(Comparator.comparing(PartyData::profile, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(PartyData::role))
                    .toList();
        }
    }

    /**
     * A user pair of the arbitration-blocklist.
     *
     * @param first   the first user profile.
     * @param second  the second user profile.
     * @param addedBy the user profile that added the pair.
     */
    public record BlockData(UUID first, UUID second, UUID addedBy) {
        static List<BlockData> of(final Set<ArbitrationBlock> blocks) {
            return blocks.stream()
                    .map(block -> new BlockData(block.first(), block.second(), block.addedBy()))
                    .sorted(Comparator.comparing(BlockData::first).thenComparing(BlockData::second))
                    .toList();
        }
    }

    /**
     * The data of an arbitration ({@code arbitration}).
     *
     * @param id              the id of the arbitration; also {@code ce-subject}.
     * @param version         the version for optimistic locking.
     * @param created         the time of creation.
     * @param modified        the time of the last change, or {@code null}.
     * @param deleted         the time of deletion, or {@code null}.
     * @param name            the name.
     * @param subject         the subject, or {@code null}.
     * @param claim           the claim.
     * @param judgment        the judgment, or {@code null} while the arbitration is active.
     * @param judge           the user profile of the preceding judge, or {@code null}.
     * @param judgeName       the name of the preceding judge, or {@code null}.
     * @param judgeAssignedAt the time of the judge assignment, or {@code null}.
     * @param startedBy       the user profile that started the arbitration.
     * @param startedByName   its name.
     * @param parties         the parties.
     * @param blocklist       the arbitration-blocklist.
     */
    public record ArbitrationData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                                  OffsetDateTime deleted, String name, SubjectData subject, String claim,
                                  String judgment, UUID judge, String judgeName, OffsetDateTime judgeAssignedAt,
                                  UUID startedBy, String startedByName, List<PartyData> parties,
                                  List<BlockData> blocklist) {
        /**
         * @param arbitration the arbitration after the change.
         * @return the data of the arbitration.
         */
        public static ArbitrationData of(final Arbitration arbitration) {
            SubjectData subject = arbitration.getSubject() == null ? null
                    : new SubjectData(arbitration.getSubject().type(), arbitration.getSubject().id(),
                            arbitration.getSubject().first(), arbitration.getSubject().second());
            return new ArbitrationData(arbitration.getId(), arbitration.getVersion(), arbitration.getCreated(),
                    arbitration.getModified(), arbitration.getDeleted(), arbitration.getName(), subject,
                    arbitration.getClaim(), arbitration.getJudgment(), arbitration.getJudge(),
                    arbitration.getJudgeName(), arbitration.getJudgeAssignedAt(), arbitration.getStartedBy(),
                    arbitration.getStartedByName(), PartyData.of(arbitration.getParties()),
                    BlockData.of(arbitration.getBlocklist()));
        }
    }

    /**
     * An image of a faction: the copy in the shared image function (ADR-042). The address of the source on another
     * website is no part of it, because the DCIS never links it.
     *
     * @param image the id of the image in the shared image function.
     * @param alt   the alternative text, or {@code null}.
     */
    public record FactionImageData(UUID image, String alt) {
        static FactionImageData of(final FactionImage image) {
            return image == null ? null : new FactionImageData(image.imageId(), image.alt());
        }
    }

    /**
     * The data of a faction ({@code faction}, ADR-043): its public state. A field that the Torg Codex hides is
     * {@code null}, or the cosm {@code unknown}, as on the pages of the DCIS; the source of a field, the revision of the
     * Torg Codex, and the XP account are no part of it.
     *
     * @param id          the id of the faction, the same as in the Torg Codex; also {@code ce-subject}.
     * @param version     the version for optimistic locking.
     * @param created     the time of creation.
     * @param modified    the time of the last change, or {@code null}.
     * @param deleted     the time of deletion, or {@code null}.
     * @param slug        the slug; it never changes.
     * @param name        the name.
     * @param description the public description, or {@code null}.
     * @param cosm        the slug of the cosm.
     * @param systemName  the name of the system shown while the faction is selected, or {@code null} for the default.
     * @param logo        the logo, or {@code null}.
     * @param favicon     the favicon, or {@code null}.
     * @param symbol      the symbol image, or {@code null}.
     * @param withdrawn   the time the faction was withdrawn, or {@code null}.
     */
    public record FactionData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified,
                              OffsetDateTime deleted, String slug, String name, String description, String cosm,
                              String systemName, FactionImageData logo, FactionImageData favicon,
                              FactionImageData symbol, OffsetDateTime withdrawn) {
        /**
         * @param faction the faction after the change.
         * @return the data of the faction.
         */
        public static FactionData of(final Faction faction) {
            return new FactionData(faction.getId(), faction.getVersion(), faction.getCreated(), faction.getModified(),
                    faction.getDeleted(), faction.getSlug(), faction.getName(), faction.getDescription(),
                    faction.getCosm(), faction.getSystemName(), FactionImageData.of(faction.getLogo()),
                    FactionImageData.of(faction.getFavicon()), FactionImageData.of(faction.getSymbol()),
                    faction.getWithdrawn());
        }
    }

    /**
     * The data of the XP account of a faction ({@code faction-xp}, ADR-062): the balance after the change, without the
     * common fields.
     *
     * @param faction  the id of the faction; also {@code ce-subject}.
     * @param slug     the slug of the faction.
     * @param balance  the XP balance.
     * @param version  the version of the account for optimistic locking.
     * @param modified the time of the last change.
     */
    public record FactionXpData(UUID faction, String slug, int balance, Integer version, OffsetDateTime modified) {
        /**
         * @param account the XP account after the change.
         * @return the data of the account.
         */
        public static FactionXpData of(final FactionXp account) {
            return new FactionXpData(account.getFaction(), account.getSlug(), account.getBalance(),
                    account.getVersion(), account.getModified());
        }
    }

    /**
     * The data of a user profile ({@code user-profile}): the id and the name only, without the common fields. Every
     * other field of the profile stays inside the DCIS (decision of the user, 2026-12-27).
     *
     * @param id   the id of the user profile; also {@code ce-subject}.
     * @param name the name of the user; {@code null} in a {@code deleted} event or if the profile has none.
     */
    public record UserProfileData(UUID id, String name) {
    }
}
