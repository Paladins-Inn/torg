/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import lombok.Builder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The copy of a DCIS object in Core Earth News (ADR-065). An operative without the consent of its handler has no
 * publishable data here, whatever the event or the database says. It holds only the fields that a news text may use;
 * the internal fields of the DCIS events (internal notes, success criteria, commanders, and others) never reach it. The
 * team of a debrief or report holds only the operatives whose handlers consent; the ingestion removes the others.
 * A debrief takes its factions and its time from its briefing and its name from the mission of the briefing.
 *
 * @param ref           the kind and the DCIS id.
 * @param version       the version of the object in the DCIS.
 * @param name          the name.
 * @param summary       the description or short description.
 * @param longText      the long text of a decision point, or {@code null}.
 * @param factions      the slugs of the factions of the object.
 * @param ced           the Core Earth Date (CED), a day of the game world without a time zone; {@code null} only for an
 *                      object that arrived before CEN knew the CED.
 * @param cedAssigned   whether CEN assigned the CED, because the DCIS sent none.
 * @param happened      the time of the happening: the publish date of a note, the start of a mission, the target of a
 *                      decision point, the date of a briefing or report, or the creation of an operative.
 * @param imageUrl      the title image URL of the DCIS, or {@code null}; for the editor only.
 * @param imageId       the image id of the DCIS image function, or {@code null}; for the editor only.
 * @param outcome       the outcome of a report, or {@code null}.
 * @param xp            the XP of an operative, or {@code null}.
 * @param pseudonymized whether the DCIS marks an operative as pseudonymised, or {@code null} for other kinds.
 * @param newsConsent   whether the handler of an operative consents to its naming (ADR-041), or {@code null} for other
 *                      kinds.
 * @param dcisPublished whether a mission is published in the DCIS, or {@code null} for other kinds.
 * @param rated         the rating time of a decision point, or {@code null}.
 * @param created       the creation time in the DCIS.
 * @param modified      the last change in the DCIS, or {@code null}.
 * @param deleted       the deletion time in the DCIS, or {@code null}.
 * @param newsConsentDeclaration the version of the declaration that the handler of an operative confirmed (ADR-041), or
 *                      {@code null} without a consent and for other kinds; it tells what the consent covers.
 * @param parentId      the DCIS id of the parent: the briefing of a debrief or the mission of a briefing; {@code null}
 *                      for the other kinds.
 * @param team          the members of the team of a debrief or report, sorted by operative; empty for the other kinds.
 */
@Builder(toBuilder = true)
public record SourceObject(SourceRef ref, int version, String name, String summary, String longText,
                           Set<String> factions, LocalDate ced, boolean cedAssigned, Instant happened, String imageUrl,
                           UUID imageId, String outcome, Integer xp, Boolean pseudonymized, Boolean newsConsent,
                           Boolean dcisPublished, Instant rated, Instant created, Instant modified, Instant deleted,
                           String newsConsentDeclaration, UUID parentId, List<TeamMember> team) {
    /**
     * The first version of the declaration that covers the processing of the debriefs and reports by an AI service
     * (ADR-041). The versions are dates in ISO 8601, so their order is the order of the texts.
     */
    public static final String AI_PROCESSING_DECLARATION = "2026-12-31";
    private static final String FINGERPRINT_ALGORITHM = "SHA-256";
    private static final char SEPARATOR = '\u001f';

    /**
     * Checks the key, copies the factions, and drops the publishable data of an operative without a consent;
     * the pseudonymisation of an operative ends the consent (ADR-041).
     */
    public SourceObject {
        Objects.requireNonNull(ref, "ref");
        factions = factions == null ? Set.of() : Set.copyOf(new TreeSet<>(factions));
        team = team == null ? List.of()
                : team.stream().sorted(Comparator.comparing(TeamMember::operative)).toList();
        boolean personRemoved = Boolean.TRUE.equals(pseudonymized) && deleted != null;
        if (ref.kind() == SourceKind.OPERATIVE && (personRemoved || !Boolean.TRUE.equals(newsConsent))) {
            newsConsent = false;
            newsConsentDeclaration = null;
            name = null;
            summary = null;
            imageUrl = null;
            xp = null;
        }
    }

    /**
     * Gives an object without a CED the stored one, or else the current one of the campaign.
     *
     * @param previous the stored copy, or {@code null} at the first receipt.
     * @param campaign the current CED of the campaign.
     * @return the object with a CED.
     */
    public SourceObject dated(final SourceObject previous, final LocalDate campaign) {
        if (ced != null) {
            return this;
        }
        return previous == null || previous.ced == null
                ? toBuilder().ced(campaign).cedAssigned(true).build()
                : toBuilder().ced(previous.ced).cedAssigned(previous.cedAssigned).build();
    }

    /**
     * Tells whether this state only adds the CED that the DCIS had not sent before. The version and the time of the change
     * do not count, because filling the CED in the DCIS changes them.
     *
     * @param previous the stored copy.
     * @return {@code true} if nothing else changed, so an editor has nothing to check.
     */
    public boolean onlyFillsCed(final SourceObject previous) {
        boolean open = previous.ced == null || previous.cedAssigned;
        boolean filled = !Objects.equals(ced, previous.ced) || cedAssigned != previous.cedAssigned;
        return open && filled && equals(previous.toBuilder().ced(ced).cedAssigned(cedAssigned).version(version)
                .modified(modified).build());
    }

    /**
     * Tells whether this state only adds data that changes no text of an editor: the CED that the DCIS had not sent
     * before ({@link #onlyFillsCed(SourceObject)}), or another version of the declaration of a consent that goes on.
     * The version and the time of the change do not count, because these changes in the DCIS change them.
     *
     * @param previous the stored copy.
     * @return {@code true} if nothing else changed, so an editor has nothing to check.
     */
    public boolean onlyAddsData(final SourceObject previous) {
        boolean cedOpen = previous.ced == null || previous.cedAssigned;
        boolean cedFilled = cedOpen && (!Objects.equals(ced, previous.ced) || cedAssigned != previous.cedAssigned);
        boolean declared = !Objects.equals(newsConsentDeclaration, previous.newsConsentDeclaration);
        SourceObjectBuilder expected = previous.toBuilder().version(version).modified(modified)
                .newsConsentDeclaration(newsConsentDeclaration);
        if (cedOpen) {
            expected.ced(ced).cedAssigned(cedAssigned);
        }
        boolean added = cedFilled || declared;
        if (previous.parentId == null && parentId != null) {
            expected.parentId(parentId);
            added = true;
        }
        if (previous.team.isEmpty() && !team.isEmpty()) {
            expected.team(team);
            added = true;
        }
        if (ref.kind() == SourceKind.DEBRIEF) {
            added |= filledByTheJoin(previous, expected);
        }
        return added && equals(expected.build());
    }

    /** Takes the fields of the join that the stored debrief did not have yet. */
    private boolean filledByTheJoin(final SourceObject previous, final SourceObjectBuilder expected) {
        boolean filled = false;
        if (previous.factions.isEmpty() && !factions.isEmpty()) {
            expected.factions(factions);
            filled = true;
        }
        if (previous.happened == null && happened != null) {
            expected.happened(happened);
            filled = true;
        }
        if (previous.name == null && name != null) {
            expected.name(name);
            filled = true;
        }
        return filled;
    }

    /**
     * Completes a debrief from its parents: the factions and the time of the game of its briefing, and the name of the
     * mission of the briefing. A missing parent leaves the fields empty, so a debrief without its briefing has no
     * faction and gets no draft. Every other kind stays as it is.
     *
     * @param briefing the copy of the briefing, or {@code null}.
     * @param mission  the copy of the mission of the briefing, or {@code null}.
     * @return the completed debrief.
     */
    public SourceObject joined(final SourceObject briefing, final SourceObject mission) {
        if (ref.kind() != SourceKind.DEBRIEF) {
            return this;
        }
        return toBuilder().factions(briefing == null ? Set.of() : briefing.factions)
                .happened(briefing == null ? null : briefing.happened)
                .name(mission == null ? null : mission.name).build();
    }

    /**
     * @param operatives the operatives whose handlers consent to their naming.
     * @return the object with the members of its team among these operatives only.
     */
    public SourceObject keepingTeam(final Set<UUID> operatives) {
        return toBuilder().team(team.stream().filter(member -> operatives.contains(member.operative())).toList())
                .build();
    }

    /**
     * Tells whether the handler of an operative consents to the processing of the debriefs and reports of the
     * operative by an AI service: the consent exists, and its declaration is the version
     * {@value #AI_PROCESSING_DECLARATION} or a later one (ADR-041). An older consent covers the naming only.
     *
     * @return {@code true} for an operative whose consent covers the AI processing; {@code false} for every other
     *         object.
     */
    public boolean coversAiProcessing() {
        return ref.kind() == SourceKind.OPERATIVE && Boolean.TRUE.equals(newsConsent) && newsConsentDeclaration != null
                && newsConsentDeclaration.compareTo(AI_PROCESSING_DECLARATION) >= 0;
    }

    /**
     * @return {@code true} if articles may use the object: every kind but an operative without the consent of its
     * handler.
     */
    public boolean isUsable() {
        return !Boolean.FALSE.equals(newsConsent);
    }

    /**
     * @return {@code true} if the object is deleted in the DCIS.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * @return {@code true} if the object is a pseudonymised and retired operative (ADR-041): the DCIS removed the data
     *         of a person.
     */
    public boolean isPersonRemoved() {
        return Boolean.TRUE.equals(pseudonymized) && isDeleted();
    }

    /**
     * Tells whether the DCIS shows the object publicly, so its name may appear in the news ticker: a published
     * mission, a rated decision point, and a note to operatives after its publish date. A deleted object and every
     * other kind are never public here.
     *
     * @param now the current time.
     * @return {@code true} if the name of the object may be shown to readers.
     */
    public boolean isPublicInDcis(final Instant now) {
        if (isDeleted()) {
            return false;
        }
        return switch (ref.kind()) {
            case MISSION -> Boolean.TRUE.equals(dcisPublished);
            case DECISION_POINT -> rated != null;
            case NOTE_TO_OPERATIVES -> happened != null && !happened.isAfter(now);
            default -> false;
        };
    }

    /**
     * Tells whether an editor may see the object in the picker of the DCIS links (ADR-065): an object that is not
     * deleted, that is no operative without a consent, and that is a decision point (campaign-wide), public in the
     * DCIS, or of a faction of the editor. The persistence adapter applies the same rule in its query.
     *
     * @param factions the factions that the editor edits.
     * @param now      the current time.
     * @return {@code true} if the editor may link the object.
     */
    public boolean isLinkableFor(final Collection<String> factions, final Instant now) {
        if (isDeleted() || !isUsable()) {
            return false;
        }
        return ref.kind().isCampaignWide() || isPublicInDcis(now)
                || factions.stream().anyMatch(this.factions::contains);
    }

    /**
     * @return the SHA-256 of all fields as lower-case hex; equal objects have equal fingerprints, so a repeated event
     *         is recognised (ADR-065).
     */
    public String fingerprint() {
        StringBuilder canonical = new StringBuilder();
        for (Object value : new Object[]{ref.kind(), ref.id(), version, name, summary, longText,
                String.join(",", new TreeSet<>(factions)), ced, cedAssigned, happened, imageUrl, imageId, outcome, xp, pseudonymized,
                newsConsent, dcisPublished, rated, created, modified, deleted}) {
            canonical.append(value).append(SEPARATOR);
        }
        // Later fields only when they have a value, so the copies of before keep their fingerprints (ADR-065).
        if (newsConsentDeclaration != null) {
            canonical.append("declaration=").append(newsConsentDeclaration).append(SEPARATOR);
        }
        if (parentId != null) {
            canonical.append("parent=").append(parentId).append(SEPARATOR);
        }
        for (TeamMember member : team) {
            canonical.append("member=").append(member.operative()).append(SEPARATOR).append(member.description())
                    .append(SEPARATOR).append(member.outcome()).append(SEPARATOR);
        }
        return HexFormat.of().formatHex(digest(FINGERPRINT_ALGORITHM)
                .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * @param algorithm the name of the digest algorithm.
     * @return a new digest.
     * @throws IllegalStateException if the platform lacks the algorithm.
     */
    static MessageDigest digest(final String algorithm) {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Digest algorithm missing: " + algorithm, e);
        }
    }
}
