/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.core.persistence.history.web.HistoryTexts;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.Frame;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

/**
 * The changed values of a history entry (ADR-053, ADR-066) as a fragment, which the history of a data object loads when the
 * reader opens an entry. Each path lies below the history of its data object and has the same access rules. A data object or
 * an entry that the reader may not see answers 404.
 */
@Controller
@RequiredArgsConstructor
public class HistoryChangesPagesController {
    private static final String ID = "/{id:" + PageSupport.UUID_PATTERN + "}";
    private static final String CHANGES = "/history/{entry:" + PageSupport.UUID_PATTERN + "}/changes";

    private final OperativeQuery operatives;
    private final FactionQuery factionQuery;
    private final MissionQuery missions;
    private final BriefingQuery briefings;
    private final DebriefQuery debriefs;
    private final ReportQuery reports;
    private final NoteToOperativesQuery notes;
    private final ArbitrationQuery arbitrations;
    private final HistoryChangeQuery query;
    private final OperativeCallerFactory callers;
    private final Factions factions;
    private final MessageLocalizer t;
    private final UserTime time;

    /**
     * @param id             the id of the operative.
     * @param entry          the id of the history entry.
     * @param faction        the faction named by the request, if any.
     * @param authentication the user, if any.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(Frame.OPERATIVES + ID + CHANGES)
    public String operative(@PathVariable final UUID id, @PathVariable final UUID entry,
                            @RequestParam(required = false) final String faction, final Authentication authentication,
                            final Model model) {
        return show(operatives.findByIdForRequest(id, faction).map(HistoryOwner::of), entry,
                callers.from(authentication), model);
    }

    /**
     * @param slug           the slug of the faction.
     * @param entry          the id of the history entry.
     * @param authentication the user, if any.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(FactionPagesController.LIST_PATH + "/{slug}" + CHANGES)
    public String faction(@PathVariable final String slug, @PathVariable final UUID entry,
                          final Authentication authentication, final Model model) {
        return show(factionQuery.findBySlug(slug).map(HistoryOwner::of), entry, callers.from(authentication), model);
    }

    /**
     * @param id             the id of the mission.
     * @param entry          the id of the history entry.
     * @param faction        the faction named by the request, if any.
     * @param authentication the user, if any.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(Frame.MISSIONS + ID + CHANGES)
    public String mission(@PathVariable final UUID id, @PathVariable final UUID entry,
                          @RequestParam(required = false) final String faction, final Authentication authentication,
                          final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return show(missions.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .map(HistoryOwner::of), entry, caller, model);
    }

    /**
     * @param id             the id of the briefing.
     * @param entry          the id of the history entry.
     * @param faction        the faction named by the request, if any.
     * @param authentication the user.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(Frame.BRIEFINGS + ID + CHANGES)
    public String briefing(@PathVariable final UUID id, @PathVariable final UUID entry,
                           @RequestParam(required = false) final String faction, final Authentication authentication,
                           final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return show(briefings.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .map(HistoryOwner::of), entry, caller, model);
    }

    /**
     * @param id             the id of the debrief.
     * @param entry          the id of the history entry.
     * @param faction        the faction named by the request, if any.
     * @param authentication the user.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(Frame.DEBRIEFS + ID + CHANGES)
    public String debrief(@PathVariable final UUID id, @PathVariable final UUID entry,
                          @RequestParam(required = false) final String faction, final Authentication authentication,
                          final Model model) {
        OperativeCaller caller = callers.from(authentication);
        boolean deleted = DeletedEntries.mayInclude(caller);
        return show(debriefs.findByIdForRequest(id, faction, deleted, caller).flatMap(debrief ->
                briefings.findByIdForRequest(debrief.getBriefing(), faction, deleted, caller)
                        .map(briefing -> HistoryOwner.of(debrief, briefing))), entry, caller, model);
    }

    /**
     * @param id             the id of the report.
     * @param entry          the id of the history entry.
     * @param faction        the faction named by the request, if any.
     * @param authentication the user.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(ReportPagesController.LIST_PATH + ID + CHANGES)
    public String report(@PathVariable final UUID id, @PathVariable final UUID entry,
                         @RequestParam(required = false) final String faction, final Authentication authentication,
                         final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return show(reports.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .map(HistoryOwner::of), entry, caller, model);
    }

    /**
     * @param id             the id of the note to operatives.
     * @param entry          the id of the history entry.
     * @param faction        the faction named by the request, if any.
     * @param authentication the user.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(NotePagesController.LIST_PATH + ID + CHANGES)
    public String note(@PathVariable final UUID id, @PathVariable final UUID entry,
                       @RequestParam(required = false) final String faction, final Authentication authentication,
                       final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return show(notes.findByIdForRequest(id, faction, DeletedEntries.mayInclude(caller), caller)
                .map(HistoryOwner::of), entry, caller, model);
    }

    /**
     * @param id             the id of the arbitration.
     * @param entry          the id of the history entry.
     * @param authentication the user.
     * @param model          the model.
     * @return the fragment.
     */
    @GetMapping(ArbitrationPagesController.LIST_PATH + ID + CHANGES)
    public String arbitration(@PathVariable final UUID id, @PathVariable final UUID entry,
                              final Authentication authentication, final Model model) {
        OperativeCaller caller = callers.from(authentication);
        return show(arbitrations.findById(id, DeletedEntries.mayInclude(caller), caller).map(HistoryOwner::of), entry,
                caller, model);
    }

    private String show(final Optional<HistoryOwner> owner, final UUID entry, final OperativeCaller caller,
                        final Model model) {
        HistoryChanges changes = owner.flatMap(found -> query.changes(found, entry, caller))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return render(changes, t, time, factions, model);
    }

    /**
     * @param changes  the comparison.
     * @param t        the localizer.
     * @param time     the formats of the reader.
     * @param factions the names of the factions.
     * @param model    the model.
     * @return the fragment with the values before and after.
     */
    static String render(final HistoryChanges changes, final MessageLocalizer t, final UserTime time,
                         final Factions factions, final Model model) {
        model.addAttribute("view", ChangesView.of(HistoryTexts.forLocale(t.locale()), changes.previousKnown(),
                changes.changes().stream().map(change -> new FieldChange(change.field(),
                        change.beforeHidden() ? ChangesView.NOT_SHOWN : change.before(), change.after()))
                        .toList(),
                new HistoryChangeLabels(t, time, factions.labels(t), changes.names()), time::dateTime));
        return ChangesView.VIEW;
    }
}
