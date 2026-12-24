/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointVisibility;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.CommanderFactionsView;
import de.paladinsinn.torg.dcis.web.model.CosmBadge;
import de.paladinsinn.torg.dcis.web.model.FactionChoice;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.FactionDetailView;
import de.paladinsinn.torg.dcis.web.model.FactionFormInput;
import de.paladinsinn.torg.dcis.web.model.FactionFormView;
import de.paladinsinn.torg.dcis.web.model.FactionListView;
import de.paladinsinn.torg.dcis.web.model.FactionRow;
import de.paladinsinn.torg.dcis.web.model.FactionXpView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.text.NumberFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the view models of the faction pages (ADR-043). A faction is addressed by its slug in every URL of the pages;
 * its display name comes from the catalog bundles ({@code faction.<slug>}) with the name of the table as fallback.
 */
@Component
@RequiredArgsConstructor
public class FactionViewMapper {
    /** Factions per list page. */
    public static final int PAGE_SIZE = 20;

    private final MessageLocalizer t;
    private final HistoryQuery history;
    private final Factions factions;

    /**
     * @param faction the faction.
     * @return the translated name of a known faction, otherwise the name of the table.
     */
    public String name(final Faction faction) {
        String key = "faction." + faction.getSlug();
        String translated = t.lookup(key);
        return key.equals(translated) ? faction.getName() : translated;
    }

    /**
     * @param all      the factions the viewer can see.
     * @param chosen   the slugs of the factions the commander runs missions and notes to operatives for.
     * @param editable whether the viewer may change the choice.
     * @param url      the target of the form.
     * @param version  the version of the profile.
     * @return the choice of the commander factions; for a viewer who may not change it only the chosen factions.
     */
    public CommanderFactionsView commanderFactions(final List<Faction> all, final Set<String> chosen,
                                                   final boolean editable, final String url, final Integer version) {
        return new CommanderFactionsView(editable, url, version, all.stream()
                .map(faction -> new FactionChoice(faction.getSlug(), name(faction), cosm(faction),
                        chosen.contains(faction.getSlug())))
                .filter(choice -> editable || choice.checked())
                .toList());
    }

    private CosmBadge cosm(final Faction faction) {
        return CosmBadge.of(faction.getCosm(), t.label("cosm", faction.getCosm()));
    }

    /**
     * @param frame the layout data.
     * @param page  the factions of the page (zero based).
     * @return the list page.
     */
    public FactionListView list(final Frame frame, final Page<Faction> page) {
        return list(frame, page, null);
    }

    /**
     * @param frame    the layout data.
     * @param page     the found factions.
     * @param balances the XP accounts of the factions by slug (ADR-062); {@code null} shows no balances.
     * @return the list with the XP balance of every faction; a faction without a booking has {@code 0}.
     */
    public FactionListView list(final Frame frame, final Page<Faction> page, final Map<String, FactionXp> balances) {
        List<FactionRow> rows = page.content().stream()
                .map(faction -> new FactionRow(frame.factionPageUrl(faction.getSlug()), faction.getSlug(),
                        name(faction), cosm(faction), balances == null ? null
                        : number(balances.containsKey(faction.getSlug())
                        ? balances.get(faction.getSlug()).getBalance() : 0)))
                .toList();
        // Only ORGA and ADMIN create factions (ADR-043).
        return new FactionListView(frame, rows, frame.privileged(), Paging.of(page, number -> pageUrl(frame, number)));
    }

    private static String pageUrl(final Frame frame, final int page) {
        return UriComponentsBuilder.fromPath(frame.factionListUrl()).queryParam("page", page).toUriString();
    }

    /**
     * @param frame   the layout data.
     * @param faction the faction.
     * @param caller  the viewer; only ORGA and ADMIN get the edit and delete controls.
     * @return the read-only detail page.
     */
    public FactionDetailView detail(final Frame frame, final Faction faction, final OperativeCaller caller) {
        return detail(frame, faction, caller, null, null, List.of());
    }

    /**
     * @param frame   the layout data.
     * @param faction the faction.
     * @param caller  the viewer.
     * @param account the XP account of the faction (ADR-062); {@code null} shows no balance.
     * @param value   the submitted balance to show again after an error; {@code null} for the stored balance.
     * @param errors  the localised errors of the last change of the balance.
     * @return the detail page with the XP balance and, for JUDGE, ORGA, and ADMIN, the form that changes it.
     */
    public FactionDetailView detail(final Frame frame, final Faction faction, final OperativeCaller caller,
                                    final FactionXp account, final String value, final List<String> errors) {
        String base = frame.factionPageUrl(faction.getSlug());
        FactionXpView xp = account == null ? null : new FactionXpView(number(account.getBalance()),
                value != null ? value : String.valueOf(account.getBalance()), account.getVersion(),
                DecisionPointVisibility.canChangeXp(caller), base + "/xp", errors);
        return new FactionDetailView(frame, faction.getId().toString(), faction.getSlug(), name(faction),
                faction.getDescription(), cosm(faction), faction.getCosmId().toString(), faction.getSystemName(), t.date(faction.getCreated()),
                t.date(faction.getModified()), caller.isPrivileged(), base + "/edit", base + "/delete", base + "/history",
                xp);
    }

    private String number(final int value) {
        return NumberFormat.getIntegerInstance(t.locale()).format(value);
    }

    /**
     * @param frame   the layout data.
     * @param faction the faction to edit; {@code null} when creating one.
     * @param input   the submitted values to show again; {@code null} to show the stored ones.
     * @param errors  the localized errors.
     * @return the create or edit form.
     */
    public FactionFormView form(final Frame frame, final Faction faction, final FactionFormInput input,
                                final List<String> errors) {
        boolean create = faction == null;
        FactionFormInput values = input != null ? input : (create ? new FactionFormInput(null, null, null, Faction.DEFAULT_COSM, null, null)
                : new FactionFormInput(faction.getSlug(), faction.getName(), faction.getDescription(),
                faction.getCosm(), faction.getSystemName(), null,
                faction.getVersion() == null ? null : faction.getVersion().toString()));
        // The History entry input starts with the default text of the change (ADR-053).
        String historyEntry = input != null ? input.historyEntry() : history.defaultText(HistoryOwnerType.FACTION,
                create ? HistoryAction.CREATED : HistoryAction.MODIFIED);
        if (create) {
            return new FactionFormView(frame, true, frame.newFactionUrl(), frame.factionListUrl(), null,
                    values.slug(), FactionSlug.MAX_LENGTH, null, null, values.name(), values.description(),
                    values.cosm(), cosmOptions(values.cosm()), null, null, values.systemName(), historyEntry, null, null,
                    errors, null);
        }
        String base = frame.factionPageUrl(faction.getSlug());
        // The slug never changes, so the form shows the stored one even after a submission.
        return new FactionFormView(frame, false, base + "/edit", base, faction.getId().toString(), faction.getSlug(),
                FactionSlug.MAX_LENGTH, t.date(faction.getCreated()), t.date(faction.getModified()), values.name(),
                values.description(), faction.getCosm(), List.of(), cosm(faction), faction.getCosmId().toString(),
                values.systemName(), historyEntry,
                base + "/history", base + "/delete", errors,
                // The version the form was opened with goes back hidden; a submitted form keeps its own (to-do 37).
                values.version());
    }

    private List<Option> cosmOptions(final String selected) {
        return factions.codexCosms().stream()
                .map(slug -> new Option(slug, t.label("cosm", slug), slug.equals(selected)))
                .toList();
    }

    /**
     * Translates the violations. The slug rule is a regular expression; the form explains it in words instead.
     *
     * @param invalid the rejected faction.
     * @return the localized errors.
     */
    public List<String> errors(final InvalidFactionException invalid) {
        return invalid.violationCodes().stream()
                .map(violation -> Violation.PATTERN.equals(violation.code())
                        ? t.text("factions.violation.slug", t.label("field", violation.field()))
                        : ViolationMessages.message(violation, t))
                .toList();
    }

    /**
     * @param frame the layout data.
     * @param title the message key of the headline.
     * @param text  the message key of the explanation.
     * @return an error page that leads back to the list of the factions.
     */
    public ErrorView error(final Frame frame, final String title, final String text) {
        return new ErrorView(frame, title, text, frame.factionListUrl());
    }
}
