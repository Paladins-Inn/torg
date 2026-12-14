/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.PortraitUrls;
import de.paladinsinn.torg.dcis.web.model.CsrfViewModel;
import de.paladinsinn.torg.dcis.web.model.DetailView;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.FormView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.ListView;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OperativeFormInput;
import de.paladinsinn.torg.dcis.web.model.Tile;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.List;

/**
 * Builds the view models of the pages. Every visible text is translated here or in the templates through the
 * {@link MessageLocalizer}; slugs and enum values are never shown raw.
 */
@Component
@RequiredArgsConstructor
public class DcisViewMapper {
    /** Operatives per list page. */
    public static final int PAGE_SIZE = 12;

    private final MessageLocalizer t;
    private final Factions factions;

    /**
     * @param request the current request.
     * @param caller  the caller (anonymous for visitors).
     * @param faction the selected faction.
     * @return the layout data.
     */
    public Frame frame(final HttpServletRequest request, final OperativeCaller caller, final String faction) {
        List<Option> factionOptions = factions.all().stream()
                .map(slug -> new Option(slug, t.label("faction", slug), slug.equals(faction)))
                .toList();
        List<Option> languages = t.supportedLocales().stream()
                .map(locale -> new Option(locale.toLanguageTag(), t.languageName(locale),
                        locale.toLanguageTag().equals(t.languageTag())))
                .toList();
        // The language switch is a GET form: it keeps the query of a GET page, but never echoes a posted form.
        List<Option> kept = "GET".equals(request.getMethod())
                ? request.getParameterMap().entrySet().stream()
                .filter(entry -> !"lang".equals(entry.getKey()))
                .flatMap(entry -> Arrays.stream(entry.getValue()).map(value -> new Option(entry.getKey(), value, false)))
                .toList()
                : List.of();
        return new Frame(t, request.getContextPath(), faction, factionOptions, languages, !caller.isAnonymous(),
                caller.name(), caller.isAnonymous() ? null : CsrfViewModel.fromRequest(request),
                request.getRequestURI(), kept);
    }

    /**
     * @param frame  the layout data.
     * @param filter the active filter.
     * @param page   the found operatives (zero based page).
     * @return the list page.
     */
    public ListView list(final Frame frame, final OperativeFilter filter,
                         final Page<Operative> page) {
        List<Option> cosms = factions.cosms().stream()
                .map(slug -> new Option(slug, t.label("cosm", slug), slug.equals(filter.cosm())))
                .toList();
        List<Option> clearances = Arrays.stream(ClearanceLevel.values())
                .map(level -> new Option(level.getFullName(), clearanceLabel(level), level == filter.clearance()))
                .toList();
        List<Tile> tiles = page.content().stream()
                .map(operative -> new Tile(
                        frame.ctx() + "/" + frame.faction() + "/" + operative.getId(),
                        operative.getName(),
                        PortraitUrls.resolve(operative.getPortraitUrl(), frame.ctx()),
                        clearanceLabel(operative.getClearance()),
                        t.label("cosm", operative.getCosm()),
                        operative.getOccupation(),
                        operative.isRetired()))
                .toList();
        int pages = Math.max(page.totalPages(), 1);
        int current = page.page() + 1;
        return new ListView(frame, filter.text(), cosms, clearances, filter.includeRetired(), tiles, current, pages,
                page.totalElements(),
                current > 1 ? pageUrl(frame, filter, current - 1) : null,
                current < pages ? pageUrl(frame, filter, current + 1) : null);
    }

    private String pageUrl(final Frame frame, final OperativeFilter filter,
                           final int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(frame.listUrl());
        if (filter.text() != null) {
            builder.queryParam("q", "{q}");
        }
        if (filter.cosm() != null) {
            builder.queryParam("cosm", filter.cosm());
        }
        if (filter.clearance() != null) {
            builder.queryParam("clearance", filter.clearance().getFullName());
        }
        if (filter.includeRetired()) {
            builder.queryParam("includeRetired", true);
        }
        return builder.queryParam("page", page).encode().buildAndExpand(filter.text()).toUriString();
    }

    /**
     * @param frame    the layout data.
     * @param operative the operative.
     * @param caller   the viewer; decides which fields are shown.
     * @return the read-only detail page.
     */
    public DetailView detail(final Frame frame, final Operative operative, final OperativeCaller caller) {
        String base = frame.ctx() + "/" + frame.faction() + "/" + operative.getId();
        return new DetailView(frame, operative.getId().toString(), operative.getName(),
                t.label("cosm", operative.getCosm()), operative.getOccupation(), xp(operative),
                status(operative), t.date(operative.getCreated()), t.date(operative.getModified()),
                operative.isRetired() ? t.date(operative.getDeleted()) : t.text("operative.none"),
                operative.getDescription(),
                OperativeVisibility.canSeeOwner(operative, caller) ? operative.getNameSpace() : null,
                OperativeVisibility.canSeeNotes(operative, caller) ? operative.getNotes() : null,
                PortraitUrls.resolve(operative.getPortraitUrl(), frame.ctx()),
                OperativeVisibility.canEdit(operative, caller), base + "/edit");
    }

    /**
     * @param frame     the layout data.
     * @param operative the operative to edit; {@code null} when registering a new one.
     * @param input     the submitted values to show again; {@code null} to show the stored ones.
     * @param caller    the user.
     * @param errors    the localized errors.
     * @return the create or edit form.
     */
    public FormView form(final Frame frame, final Operative operative, final OperativeFormInput input,
                         final OperativeCaller caller, final List<String> errors) {
        boolean create = operative == null;
        OperativeFormInput values = input != null ? input : (create ? defaults() : stored(operative));
        String base = frame.ctx() + "/" + frame.faction() + "/";
        List<Option> cosms = factions.cosms().stream()
                .map(slug -> new Option(slug, t.label("cosm", slug), slug.equals(values.cosm())))
                .toList();
        return new FormView(frame, create,
                create ? base + "new" : base + operative.getId() + "/edit",
                create ? base : base + operative.getId(),
                create ? null : operative.getId().toString(),
                create ? null : operative.getNameSpace(),
                create ? null : status(operative),
                create ? null : t.date(operative.getCreated()),
                create ? null : t.date(operative.getModified()),
                create ? null : (operative.isRetired() ? t.date(operative.getDeleted()) : t.text("operative.none")),
                !create && operative.isRetired(),
                values.name(), cosms, values.occupation(), values.portraitUrl(),
                create ? null : PortraitUrls.resolve(operative.getPortraitUrl(), frame.ctx()),
                values.description(), values.xp(), values.notes(), caller.isPrivileged(), errors);
    }

    /**
     * @param frame the layout data.
     * @param title the message key of the headline.
     * @param text  the message key of the explanation.
     * @return an error page.
     */
    public ErrorView error(final Frame frame, final String title, final String text) {
        return new ErrorView(frame, title, text);
    }

    /**
     * @param level the clearance level.
     * @return the symbol and translated name, e.g. "α - Alpha".
     */
    public String clearanceLabel(final ClearanceLevel level) {
        return level.getSymbol() + " - " + t.label("clearance", level.getFullName());
    }

    private String xp(final Operative operative) {
        return t.text("operative.xp.value", operative.getXp(), clearanceLabel(operative.getClearance()));
    }

    private String status(final Operative operative) {
        return t.label("status", operative.isRetired() ? "retired" : "active");
    }

    private static OperativeFormInput stored(final Operative operative) {
        return new OperativeFormInput(operative.getName(), operative.getCosm(), operative.getOccupation(),
                operative.getPortraitUrl(), operative.getDescription(), String.valueOf(operative.getXp()),
                operative.getNotes());
    }

    /**
     * @return the default values of the form to register a new operative.
     */
    public static OperativeFormInput defaults() {
        return new OperativeFormInput(null, Operative.CORE_EARTH, null, null, null, "0", null);
    }
}
