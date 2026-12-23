/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading briefings ({@link BriefingVisibility}). A briefing that the caller may not see looks exactly
 * like a missing one. The commander is personal data: a caller who may not see it gets the briefing without
 * commander. Deleted briefings follow ADR-007 ({@link DeletedEntries}).
 *
 * @author klenkes74
 * @since 2.0.1
 */
public interface BriefingQuery {
    /**
     * Loads one briefing by its id; the stored briefing determines the faction (ADR-043).
     *
     * @param id               the id of the briefing.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted briefing is returned too.
     * @param caller           the reader.
     * @return the briefing; empty if it does not exist, belongs to another or an unknown faction, is deleted, or the
     *         caller may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted briefings and the caller may not see
     *                                        them.
     */
    Optional<Briefing> findByIdForRequest(UUID id, String requestedFaction, boolean includeDeleted,
                                          OperativeCaller caller);

    /**
     * Pages the briefings of a faction that the caller may see, the earliest date first: the briefing list, the
     * briefings of a mission ({@link BriefingFilter#ofMission(UUID)}), and the briefing calendar
     * ({@link BriefingFilter#between(java.time.OffsetDateTime, java.time.OffsetDateTime)}).
     * The briefings of a commander, for the page of the commander, are {@link BriefingFilter#ofCommander(UUID)}.
     *
     * @param faction the faction (tenant) slug.
     * @param filter  the search criteria.
     * @param request the requested page.
     * @param caller  the reader; must be signed in.
     * @return a page of the briefings.
     * @throws UnknownFactionException        if the faction is not known.
     * @throws OperativeAccessDeniedException if the caller is anonymous, names another commander without being a
     *                                        manager, or asks for deleted briefings and may not see them.
     */
    Page<Briefing> search(String faction, BriefingFilter filter, PageRequest request, OperativeCaller caller);

    /**
     * Pages the briefings an operative is registered for, the latest date first, with mission, date, location, the
     * status of the registration, and the success of the operative in the debrief. The operative determines the
     * faction like {@link OperativeQuery#findByIdForRequest(UUID, String)}; its briefings may belong to other
     * factions. The caller sees only the briefings they may see; the owner of the operative sees all of them, an
     * anonymous caller none.
     *
     * @param operative        the id of the operative.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether deleted briefings are listed too.
     * @param request          the requested page.
     * @param caller           the reader.
     * @return a page of the briefings of the operative.
     * @throws OperativeNotFoundException     if the operative does not exist or belongs to another faction.
     * @throws OperativeAccessDeniedException if the request asks for deleted briefings and the caller may not see
     *                                        them.
     */
    Page<OperativeBriefing> briefingsOfOperative(UUID operative, String requestedFaction, boolean includeDeleted,
                                                 PageRequest request, OperativeCaller caller);

    /**
     * Lists the registered operatives of a briefing in the order of their registration, with the data of their tiles.
     *
     * @param briefing         the id of the briefing.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the reader.
     * @return the registered operatives.
     * @throws BriefingNotFoundException if the briefing does not exist, belongs to another faction, is deleted, or the
     *                                   caller may not see it.
     */
    List<ParticipantTile> participants(UUID briefing, String requestedFaction, OperativeCaller caller);

    /**
     * Lists the operatives that take part in the briefings of a mission, for the tiles of the operatives on the page
     * of the mission: the operatives with a confirmed registration for an active briefing of the faction that the
     * caller may see, each once, ordered by name.
     *
     * @param mission the id of the mission.
     * @param faction the faction (tenant) slug of the briefings.
     * @param caller  the reader; an anonymous caller gets none.
     * @return the operatives of the mission.
     */
    List<ParticipantTile> operativesOfMission(UUID mission, String faction, OperativeCaller caller);

    /**
     * Lists the commanders of the briefings of a mission, for the tiles of the commanders on the page of the mission:
     * the commanders of the active briefings of the faction that the caller may see and whose commander the caller
     * may see, each once, in alphabetical order.
     *
     * @param mission the id of the mission.
     * @param faction the faction (tenant) slug of the briefings.
     * @param caller  the reader; an anonymous caller gets none.
     * @return the user profiles of the commanders, ordered by name; a briefing of the organisation names none.
     */
    List<ProfileName> commandersOfMission(UUID mission, String faction, OperativeCaller caller);

    /**
     * The briefings and their teams of {@link #participants(UUID, String, OperativeCaller)}, deleted ones included on
     * request. Only {@code ADMIN}, {@code JUDGE}, and {@code ORGA} may ask for deleted briefings (ADR-007,
     * {@link DeletedEntries}).
     *
     * @param briefing         the id of the briefing.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param includeDeleted   whether a deleted briefing is read too.
     * @param caller           the reader.
     * @return the registered operatives.
     * @throws BriefingNotFoundException      if the briefing does not exist, belongs to another faction, is deleted
     *                                        without the request, or the caller may not see it.
     * @throws OperativeAccessDeniedException if the request asks for deleted briefings and the caller may not see
     *                                        them.
     */
    List<ParticipantTile> participants(UUID briefing, String requestedFaction, boolean includeDeleted,
                                       OperativeCaller caller);

    /**
     * The narrow view of an active briefing for the registration of an operative: for signed-in callers with an active
     * operative of any faction (an operative of another faction registers tentatively), for the commander, and for the
     * managers. A handler registers only for the briefings of published missions.
     *
     * @param briefing         the id of the briefing.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the caller.
     * @return the view; empty if the briefing does not exist, is deleted, belongs to another or an unknown faction, or
     *         the caller may not register for it.
     */
    Optional<RegistrationView> findForRegistration(UUID briefing, String requestedFaction, OperativeCaller caller);

    /**
     * Tells whether {@link BriefingCommand#register} would register the operative now: the briefing is active and
     * reachable for the caller, the operative exists, is not retired, belongs to the caller (or the caller is the
     * commander or a manager), and has no registration yet, or a declined one and the caller is the commander or a
     * manager; and the briefing is not full.
     *
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param briefing         the id of the briefing.
     * @param operative        the id of the operative.
     * @param caller           the caller.
     * @return {@code true} if a registration would be created.
     */
    boolean mayRegister(String requestedFaction, UUID briefing, UUID operative, OperativeCaller caller);

    /**
     * The choices of {@link BriefingCommand#add}: the active operatives of the faction of the briefing without a
     * confirmed registration for it, ordered by name. Only the commander, {@code JUDGE}, and {@code ADMIN} get them;
     * {@code ORGA} does not add.
     *
     * @param briefing         the id of the briefing.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the caller.
     * @return the operatives that may be added; empty if the briefing does not exist, is deleted, belongs to another
     *         or an unknown faction, or the caller may not change it.
     */
    List<Operative> addableOperatives(UUID briefing, String requestedFaction, OperativeCaller caller);

    /**
     * The further choices of {@link BriefingCommand#add}: the active operatives of the other known factions without a
     * confirmed registration for the briefing, ordered by faction (in the order of the catalog) and then by name.
     * Adding one of them needs the acknowledgement of the faction mismatch. The same callers as for
     * {@link #addableOperatives} get them.
     *
     * @param briefing         the id of the briefing.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @param caller           the caller.
     * @return the operatives of the other factions that may be added; empty in the cases of
     *         {@link #addableOperatives}.
     */
    List<Operative> addableOperativesOfOtherFactions(UUID briefing, String requestedFaction, OperativeCaller caller);
}
