/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.springframework.beans.factory.annotation.Autowired;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.NoteDetailView;
import de.paladinsinn.torg.dcis.web.model.NoteFormInput;
import de.paladinsinn.torg.dcis.web.model.NoteFormView;
import de.paladinsinn.torg.dcis.web.model.NoteListView;
import de.paladinsinn.torg.dcis.web.model.NoteTile;
import de.paladinsinn.torg.dcis.web.model.Option;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.function.UnaryOperator;
import de.paladinsinn.torg.dcis.support.PortraitUrls;

/**
 * Builds the view models of the pages of the notes to operatives. Every visible text is translated here or in the
 * templates; faction slugs are never shown raw.
 */
@Component
public class NoteViewMapper {
    /** Notes per list page without a choice of the reader (ADR-054). */
    public static final int PAGE_SIZE = PageSize.LIST.limit();

    private final MessageLocalizer t;
    private final Factions factions;
    private final HistoryQuery history;
    /** The time functions in the zone of the user (ADR-044). */
    private final UserTime time;

    /**
     * @param t        the localizer.
     * @param factions the factions.
     * @param history  the history texts.
     * @param time     the time functions in the zone of the user.
     */
    @Autowired
    public NoteViewMapper(final MessageLocalizer t, final Factions factions, final HistoryQuery history,
                          final UserTime time) {
        this.t = t;
        this.factions = factions;
        this.history = history;
        this.time = time;
    }

    // Explicit constructor: it keeps the configured default zone torg.i18n.time-zone (tests, older callers).
    public NoteViewMapper(final MessageLocalizer t, final Factions factions, final TorgI18nProperties properties,
                          final HistoryQuery history) {
        this(t, factions, history, FormDates.configured(properties));
    }

    /**
     * @return the time functions in the zone of the user, for the date fields of the note form.
     */
    public UserTime time() {
        return time;
    }

    /**
     * @param frame the layout data.
     * @param note  the note.
     * @return the tile of the note.
     */
    public NoteTile tile(final Frame frame, final NoteToOperatives note) {
        return new NoteTile(
                frame.url(NotePagesController.LIST_PATH + "/" + note.getId()),
                note.getName(),
                factionNames(note),
                time.date(note.getPublishDate()),
                time.date(note.getStart()) + " – " + time.date(note.getEnd()),
                note.isDeleted(),
                frame.image(note.getImageUrl()), Ceds.label(time, note.getCed()));
    }

    /**
     * @param frame  the layout data.
     * @param filter the active filter.
     * @param caller the reader.
     * @param page   the found notes (zero based page).
     * @return the list page.
     */
    public NoteListView list(final Frame frame, final NoteToOperativesFilter filter, final OperativeCaller caller,
                             final Page<NoteToOperatives> page) {
        String list = frame.ctx() + NotePagesController.LIST_PATH;
        return new NoteListView(frame, filter.text(), filter.includeDeleted(),
                DeletedEntries.mayInclude(caller),
                NoteToOperativesVisibility.canManage(caller), list + "/new", list,
                page.content().stream().map(note -> tile(frame, note)).toList(),
                PageSizes.paging(page, number -> pageUrl(list, filter, number)));
    }

    private static String pageUrl(final String list, final NoteToOperativesFilter filter, final int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(list);
        if (filter.text() != null) {
            builder.queryParam("q", "{q}");
        }
        if (filter.includeDeleted()) {
            builder.queryParam("includeDeleted", true);
        }
        return builder.queryParam("page", page).encode().buildAndExpand(filter.text()).toUriString();
    }

    /**
     * @param frame  the layout data.
     * @param note   the note.
     * @param caller the reader; decides which fields and actions are shown.
     * @param errors the translated errors of an assignment.
     * @return the detail page.
     */
    public NoteDetailView detail(final Frame frame, final NoteToOperatives note, final OperativeCaller caller,
                                 final List<String> errors) {
        String base = frame.ctx() + NotePagesController.LIST_PATH + "/" + note.getId();
        boolean manage = NoteToOperativesVisibility.canManage(caller);
        UnaryOperator<String> label = factions.labels(t);
        List<Option> assignable = manage && !note.isDeleted()
                ? factions.choices(List.of()).stream().filter(slug -> !note.isAssignedTo(slug))
                .map(slug -> new Option(slug, label.apply(slug), false)).toList()
                : List.of();
        return new NoteDetailView(frame, note.getId().toString(), note.getName(), factionNames(note),
                note.getDescription(),
                NoteToOperativesVisibility.seesAll(caller) ? note.getInternalNote() : null,
                time.date(note.getPublishDate()), time.date(note.getStart()), time.date(note.getEnd()),
                String.valueOf(note.getPeriod()), t.date(note.getCreated()), t.date(note.getModified()),
                note.isDeleted() ? t.date(note.getDeleted()) : null, manage, errors, assignable, base + "/edit",
                base + "/delete", base + "/restore", base + "/factions", base + "/history", base + "/reports",
                frame.ctx() + NotePagesController.LIST_PATH, frame.image(note.getImageUrl()), Ceds.label(time, note.getCed()));
    }

    /**
     * @param frame  the layout data.
     * @param stored the note to edit; {@code null} when creating.
     * @param input  the submitted values to show again; {@code null} to show the stored ones.
     * @param draft  the draft of a new note; used when creating without input.
     * @param errors the translated errors.
     * @return the create or edit form.
     */
    public NoteFormView form(final Frame frame, final NoteToOperatives stored, final NoteFormInput input,
                             final NoteToOperatives draft, final List<String> errors) {
        boolean create = stored == null;
        NoteToOperatives source = create ? draft : stored;
        NoteFormInput values = input != null ? input : inputOf(source);
        String historyEntry = input != null ? input.historyEntry() : history.defaultText(
                HistoryOwnerType.NOTE_TO_OPERATIVE, create ? HistoryAction.CREATED : HistoryAction.MODIFIED);
        List<String> selected = values.factions() == null ? List.of() : values.factions();
        UnaryOperator<String> label = factions.labels(t);
        List<Option> options = factions.choices(selected).stream()
                .map(slug -> new Option(slug, label.apply(slug), selected.contains(slug))).toList();
        String list = frame.ctx() + NotePagesController.LIST_PATH;
        return new NoteFormView(frame, create,
                create ? list + "/new" : list + "/" + stored.getId() + "/edit",
                create ? list : list + "/" + stored.getId(),
                create ? null : stored.getId().toString(),
                create ? null : input != null ? input.shownPublishDate() : stored.getPublishDate().toInstant().toString(),
                create ? List.of() : shownFactions(input, stored),
                values.name(), options, values.description(), values.internalNote(), values.publishDate(),
                values.start(), values.period(), historyEntry,
                create ? null : list + "/" + stored.getId() + "/history", errors,
                input != null ? input.imageUrl() : source.getImageUrl(),
                create ? null : PortraitUrls.resolve(stored.getImageUrl(), frame.ctx()), values.ced());
    }

    /** A refused form keeps the factions that it showed at first. */
    private static List<String> shownFactions(final NoteFormInput input, final NoteToOperatives stored) {
        if (input == null) {
            return List.copyOf(stored.getFactions());
        }
        return input.shownFactions() == null ? List.of() : input.shownFactions();
    }

    private NoteFormInput inputOf(final NoteToOperatives note) {
        return new NoteFormInput(note.getName(), List.copyOf(note.getFactions()), note.getDescription(),
                note.getInternalNote(), time.dateField(note.getPublishDate()), time.dateField(note.getStart()),
                String.valueOf(note.getPeriod()), null, Ceds.field(note.getCed()));
    }

    private List<String> factionNames(final NoteToOperatives note) {
        return note.getFactions().stream().sorted().map(factions.labels(t)).toList();
    }
}
