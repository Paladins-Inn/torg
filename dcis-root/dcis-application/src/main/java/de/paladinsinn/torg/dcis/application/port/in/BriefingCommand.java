/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Briefing;

import java.util.UUID;

/**
 * Driving port: changing briefings and the registrations of operatives ({@link BriefingVisibility}). Every change,
 * also of a registration, writes its history entry after the commit of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface BriefingCommand {
    /**
     * Creates a briefing of a mission from a draft: mission, faction, date, and location. The caller becomes the
     * commander; id, version, timestamps, and the team are new. The faction is exactly one of the factions of the
     * mission; none is selected automatically.
     *
     * @param briefing     the draft of the briefing.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Created briefing}.
     * @param caller       the caller; a commander or a manager.
     * @return the created briefing.
     * @throws OperativeAccessDeniedException if the caller may not create briefings.
     * @throws InvalidBriefingException       if the briefing violates the rules, its mission is unknown or invisible to
     *                                        the caller, the mission has no faction, or the faction is not one of
     *                                        its factions.
     */
    Briefing create(Briefing briefing, String historyEntry, OperativeCaller caller);

    /**
     * Changes faction, date, and location of a briefing; mission, commander, and team stay.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the briefing.
     * @param changes          the changed briefing; the last save wins.
     * @param historyEntry     the text of the history entry; {@code null} or blank for {@code Modified briefing}.
     * @param caller           the caller; the commander or a manager.
     * @return the changed briefing.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the briefing.
     * @throws ConcurrentChangeException      if somebody else saves the briefing at the same moment.
     * @throws InvalidBriefingException       if the briefing violates the rules or the faction is not one of the
     *                                        factions of its mission.
     */
    Briefing update(String requestedFaction, UUID id, Briefing changes, String historyEntry, OperativeCaller caller);

    /**
     * Deletes a briefing (soft delete); its debrief and history stay. Does nothing if the briefing does not exist or
     * is deleted already.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the briefing.
     * @param caller           the caller; the commander or a manager.
     * @throws OperativeAccessDeniedException if the caller may not change the briefing.
     */
    void delete(String requestedFaction, UUID id, OperativeCaller caller);

    /**
     * Restores a deleted briefing; an active briefing stays unchanged.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param id               the id of the briefing.
     * @param caller           the caller; the commander or a manager.
     * @return the restored briefing.
     * @throws BriefingNotFoundException      if the briefing does not exist or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not change the briefing.
     */
    Briefing restore(String requestedFaction, UUID id, OperativeCaller caller);

    /**
     * Registers an operative for a briefing; the registration is tentative, also for an operative of another faction.
     * A registration that exists already stays unchanged. A declined registration only the commander or a manager
     * registers again. A full briefing ({@code Briefing#isFull()}) takes no new registration.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the briefing.
     * @param operative        the id of the operative.
     * @param caller           the caller; the handler (owner) of the operative, the commander, or a manager.
     * @return the changed briefing.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, belongs to another faction, or
     *                                        the caller may not see it.
     * @throws OperativeNotFoundException     if the operative does not exist.
     * @throws OperativeAccessDeniedException if the caller may not register the operative.
     * @throws InvalidBriefingException       if the operative is retired, its registration was declined, or the
     *                                        briefing is full.
     */
    Briefing register(String requestedFaction, UUID briefing, UUID operative, OperativeCaller caller);

    /**
     * Confirms the registration of an operative: the operative takes part and occupies a place. The registration of
     * an operative of another faction only the commander confirms, and only with the explicit approval of the faction
     * mismatch. A full briefing takes no new confirmation; a confirmed registration stays unchanged.
     *
     * @param requestedFaction            the faction (tenant) slug named by the request; {@code null} if it names
     *                                    none.
     * @param briefing                    the id of the briefing.
     * @param operative                   the id of the operative.
     * @param factionMismatchAcknowledged {@code true} if the commander reviewed the note on the faction mismatch and
     *                                    approves the participation despite it.
     * @param expectedDeclined whether the caller saw the registration as declined; nobody lifts a decline unseen.
     * @param caller                      the caller; the commander or, for an operative of the faction of the
     *                                    briefing, a manager.
     * @return the changed briefing.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, or belongs to another faction.
     * @throws OperativeNotFoundException     if the operative does not exist.
     * @throws OperativeAccessDeniedException if the caller may not confirm the registration.
     * @throws InvalidBriefingException       if the operative is not registered, the faction mismatch is not approved,
     *                                        or the briefing is full.
     * @throws ConcurrentChangeException if the registration was declined, or its decline was lifted, meanwhile.
     */
    Briefing confirm(String requestedFaction, UUID briefing, UUID operative, boolean factionMismatchAcknowledged, boolean expectedDeclined,
                    OperativeCaller caller);

    /**
     * Adds an operative personally, the way of the commander to fill a place. The addition of the commander is the
     * consent of the commander: the registration is confirmed if the owner consented already or the commander owns the
     * operative, otherwise it waits for the owner. {@code JUDGE} and {@code ADMIN} add a confirmed registration; an
     * orga does not add. A declined registration does not count: the addition starts a new one. The addition uses up
     * one reserved place at once if there is one; without a reserved place, the briefing needs an open place. An
     * operative of another faction needs the acknowledgement of the faction mismatch. An operative with a confirmed
     * registration stays unchanged.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the briefing.
     * @param operative        the id of the operative.
     * @param factionMismatchAcknowledged {@code true} if the caller acknowledged that the operative belongs to another
     *                                    faction.
     * @param caller           the caller: the commander, a judge, or an admin.
     * @return the changed briefing.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not add the operative.
     * @throws OperativeNotFoundException     if the operative does not exist.
     * @throws InvalidBriefingException       if the operative is retired, the faction mismatch is not acknowledged, or
     *                                        the briefing has neither a reserved nor an open place.
     */
    Briefing add(String requestedFaction, UUID briefing, UUID operative, boolean factionMismatchAcknowledged,
                 OperativeCaller caller);

    /**
     * Declines the registration of an operative: the operative does not take part, and its handler cannot register it
     * again for this briefing.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the briefing.
     * @param operative        the id of the operative.
     * @param caller           the caller; the commander or a manager.
     * @return the changed briefing; without the commander if the caller no longer handles a registered operative
     *         and may not edit the briefing.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, or belongs to another faction.
     * @throws OperativeAccessDeniedException if the caller may not decline the registration.
     * @throws InvalidBriefingException       if the operative is not registered.
     */
    Briefing decline(String requestedFaction, UUID briefing, UUID operative, OperativeCaller caller);

    /**
     * Removes the registration of an operative. The handler cannot remove a declined registration, so the block of
     * the commander stays.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the briefing.
     * @param operative        the id of the operative.
     * @param caller           the caller; the handler (owner) of the operative, the commander, or a manager.
     * @return the changed briefing.
     * @throws BriefingNotFoundException      if the briefing does not exist, is deleted, or belongs to another faction.
     * @throws OperativeNotFoundException     if the operative does not exist.
     * @throws OperativeAccessDeniedException if the caller may not remove the registration.
     * @throws InvalidBriefingException       if the operative is not registered, or a handler removes a declined
     *                                        registration.
     */
    Briefing unregister(String requestedFaction, UUID briefing, UUID operative, OperativeCaller caller);
}
