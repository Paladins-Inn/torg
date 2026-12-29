/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.image.web.FramedImages;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBarView;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import de.paladinsinn.torg.core.persistence.history.web.HistoryFilter;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.core.persistence.history.web.HistoryOption;
import de.paladinsinn.torg.core.persistence.history.web.HistoryPaging;
import de.paladinsinn.torg.core.persistence.history.web.HistoryRow;
import de.paladinsinn.torg.core.persistence.history.web.HistoryTexts;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.PortraitUrls;
import de.paladinsinn.torg.dcis.web.model.AssignOwnerView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.CosmBadge;
import de.paladinsinn.torg.dcis.web.model.CsrfViewModel;
import de.paladinsinn.torg.dcis.web.model.DetailView;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.FormView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import de.paladinsinn.torg.dcis.web.model.ListView;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OperativeTilesView;
import de.paladinsinn.torg.dcis.web.model.Paging;
import de.paladinsinn.torg.dcis.web.model.OperativeFormInput;
import de.paladinsinn.torg.dcis.web.model.Tile;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Builds the view models of the pages. Every visible text is translated here or in the templates through the
 * {@link MessageLocalizer}; slugs and enum values are never shown raw.
 */
@Component
@RequiredArgsConstructor
public class DcisViewMapper {
    /** Operatives per list page. */
    public static final int PAGE_SIZE = 12;

    /** The id of the history fragment on every page of the DCIS. */
    private static final String HISTORY_ID = "dcis-history";

    /** The role of the administrators, without prefix; it shows the admin menu (ADR-059). */
    static final String ADMIN_ROLE = "ADMIN";

    private final MessageLocalizer t;
    private final Factions factions;
    private final FactionQuery factionQuery;
    private final HistoryQuery history;
    /** The bar of the system information (ADR-059); absent where the function is off. */
    private ObjectProvider<SystemInformationBar> systemInformation;
    /** The own profile of the caller; absent in the tests of the view models. */
    private OwnProfiles ownProfiles;
    /** The framings of the images (ADR-042); without the image function, every image shows as it is. */
    private ImageQuery images = Frame.NO_FRAMINGS;
    /** The configuration of the layout; without it, the footer shows no link to the status page. */
    private DcisWebProperties webProperties;

    /**
     * @param bar the bar of the system information, if the function is on.
     */
    // Setter injection: the bar is optional and the constructor of this class is the one of its tests.
    @Autowired(required = false)
    void setSystemInformation(final ObjectProvider<SystemInformationBar> bar) {
        this.systemInformation = bar;
    }

    /**
     * @param profiles the own profile of a request; the sidebar shows the name of the own profile.
     */
    // Setter injection: the constructor of this class is the one of its tests.
    @Autowired(required = false)
    void setOwnProfiles(final OwnProfiles profiles) {
        this.ownProfiles = profiles;
    }

    /**
     * @param images the read use case of the image function.
     */
    // Setter injection: the constructor of this class is the one of its tests.
    @Autowired(required = false)
    void setImages(final ImageQuery images) {
        this.images = images;
    }

    /**
     * @param properties the configuration of the layout; the footer links the status page of it.
     */
    // Setter injection: the constructor of this class is the one of its tests.
    @Autowired(required = false)
    void setWebProperties(final DcisWebProperties properties) {
        this.webProperties = properties;
    }

    /**
     * @param request the current request.
     * @param caller  the caller (anonymous for visitors).
     * @param faction the faction (tenant) of the page.
     * @return the layout data.
     */
    public Frame frame(final HttpServletRequest request, final OperativeCaller caller, final String faction) {
        UnaryOperator<String> label = factions.labels(t);
        List<Option> factionOptions = factions.choices(List.of(faction)).stream()
                .map(slug -> new Option(slug, label.apply(slug), slug.equals(faction)))
                .toList();
        List<Option> languages = t.supportedLocales().stream()
                .map(locale -> new Option(locale.toLanguageTag(), t.languageName(locale),
                        locale.toLanguageTag().equals(t.languageTag())))
                .toList();
        // The language switch is a GET form: it keeps the query of a GET page, but never echoes a posted form.
        List<Option> kept = "GET".equals(request.getMethod())
                ? request.getParameterMap().entrySet().stream()
                // The notification belongs to the redirect that led here; a language switch does not repeat it.
                .filter(entry -> !"lang".equals(entry.getKey()) && !Notice.PARAMETER.equals(entry.getKey()))
                .flatMap(entry -> Arrays.stream(entry.getValue()).map(value -> new Option(entry.getKey(), value, false)))
                .toList()
                : List.of();
        Brand brand = Brand.of(factionQuery.findBySlug(faction).orElse(null), t.text("brand.name"),
                request.getContextPath());
        return new Frame(t, request.getContextPath(), faction, brand, factionOptions, languages, !caller.isAnonymous(),
                caller.isPrivileged(), userName(request, caller),
                caller.isAnonymous() ? null : CsrfViewModel.fromRequest(request),
                request.getRequestURI(), kept, Notice.of(request.getParameter(Notice.PARAMETER)).orElse(null),
                DeletedEntries.mayInclude(caller), systemInformationBar(), caller.roles().contains(ADMIN_ROLE),
                new FramedImages(images), webProperties == null ? null : webProperties.getStatusUrl());
    }

    /** The name of the own profile (ADR-056); an HTMX request renders no sidebar and needs no query for it. */
    private String userName(final HttpServletRequest request, final OperativeCaller caller) {
        return ownProfiles == null || PageRequests.isHtmx(request) ? caller.name()
                : ownProfiles.displayName(request, caller.name());
    }

    /** The bar for the language of the page: every visitor sees it, anonymous visitors too (ADR-059). */
    private SystemInformationBarView systemInformationBar() {
        SystemInformationBar bar = systemInformation == null ? null : systemInformation.getIfAvailable();
        return bar == null ? null : bar.forLocale(t.locale()).orElse(null);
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
                .map(slug -> new Option(slug, factions.cosmLabel(t, slug), slug.equals(filter.cosm())))
                .toList();
        List<Option> clearances = Arrays.stream(ClearanceLevel.values())
                .map(level -> new Option(level.getFullName(), clearanceLabel(level), level == filter.clearance()))
                .toList();
        List<Tile> tiles = page.content().stream().map(operative -> tile(frame, operative)).toList();
        // Every signed in user may register an operative in the selected faction (the handler of it).
        return new ListView(frame, filter.text(), cosms, clearances, filter.includeDeleted(), frame.signedIn(), tiles,
                Paging.of(page, number -> pageUrl(frame, filter, number)));
    }

    /**
     * @param frame the layout data.
     * @param url   the URL of the fragment, target of the paging.
     * @param page  the operatives of the handler (zero based page).
     * @return the tiles of the Operatives tab of a user profile.
     */
    public OperativeTilesView handlerOperatives(final Frame frame, final String url, final Page<Operative> page) {
        return new OperativeTilesView(t, page.content().stream().map(operative -> tile(frame, operative)).toList(),
                Paging.of(page, number -> UriComponentsBuilder.fromPath(url).queryParam("page", number).toUriString()));
    }

    private Tile tile(final Frame frame, final Operative operative) {
        return new Tile(
                frame.operativeUrl(operative.getId()),
                operative.getName(),
                frame.image(operative.getPortraitUrl()),
                clearanceLabel(operative.getClearance()),
                CosmBadge.of(operative.getCosm(), factions.cosmLabel(t, operative.getCosm())),
                operative.getOccupation(),
                operative.isRetired());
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
        if (filter.includeDeleted()) {
            builder.queryParam("includeDeleted", true);
        }
        return builder.queryParam("page", page).encode().buildAndExpand(filter.text()).toUriString();
    }

    /**
     * The owner as the pages show it: the name of the user profile that owns the operative, the organisation for an
     * operative without owner (ADR-041), and a dash if the name of the profile is unknown, for example of a
     * deactivated profile (ADR-056).
     *
     * @param operative the operative.
     * @return the text of the owner.
     */
    private String ownerOf(final Operative operative) {
        if (operative.getOwner() == null) {
            return t.text("operative.organisation");
        }
        return operative.getOwnerName() == null ? t.text("operative.none") : operative.getOwnerName();
    }

    /**
     * @param frame    the layout data.
     * @param operative the operative.
     * @param caller   the viewer; decides which fields are shown.
     * @return the read-only detail page.
     */
    public DetailView detail(final Frame frame, final Operative operative, final OperativeCaller caller) {
        String base = frame.operativeUrl(operative.getId());
        return new DetailView(frame, operative.getId().toString(), operative.getName(),
                CosmBadge.of(operative.getCosm(), factions.cosmLabel(t, operative.getCosm())), operative.getOccupation(),
                xp(operative),
                status(operative), t.date(operative.getCreated()), t.date(operative.getModified()),
                operative.isRetired() ? t.date(operative.getDeleted()) : t.text("operative.none"),
                operative.getDescription(),
                OperativeVisibility.canSeeOwner(operative, caller) ? ownerOf(operative) : null,
                OperativeVisibility.canSeeNotes(operative, caller) ? operative.getNotes() : null,
                frame.image(operative.getPortraitUrl()),
                // A pseudonymized, retired operative accepts only its reactivation (ADR-041).
                !operative.isFrozen() && OperativeVisibility.canEdit(operative, caller), base + "/edit",
                base + "/history",
                operative.isRetired() && OperativeVisibility.canReactivate(operative, caller), base + "/reactivate",
                !operative.isFrozen() && OperativeVisibility.canDelete(operative, caller), base + "/pseudonymize",
                // Every operative may get another owner, but only from ORGA, JUDGE, or ADMIN (ADR-041).
                OperativeVisibility.canAssignOwner(operative, caller), base + "/owner");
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
        return form(frame, operative, input, caller, errors, null);
    }

    /**
     * @param frame     the layout data.
     * @param operative the operative to edit; {@code null} when registering a new one.
     * @param input     the submitted values to show again; {@code null} to show the stored ones.
     * @param caller    the user.
     * @param errors    the localized errors.
     * @param nameError the localized error of the name field, also part of the errors; {@code null} for none.
     * @return the create or edit form.
     */
    public FormView form(final Frame frame, final Operative operative, final OperativeFormInput input,
                         final OperativeCaller caller, final List<String> errors, final String nameError) {
        boolean create = operative == null;
        OperativeFormInput values = input != null ? input : (create ? defaults() : stored(operative));
        // The History entry input starts with the default text of the change (ADR-053).
        String historyEntry = input != null ? input.historyEntry() : history.defaultText(HistoryOwnerType.OPERATIVE,
                create ? HistoryAction.CREATED : HistoryAction.MODIFIED);
        List<Option> cosms = factions.cosmChoices(create ? null : operative.getCosm()).stream()
                .map(slug -> new Option(slug, factions.cosmLabel(t, slug), slug.equals(values.cosm())))
                .toList();
        return new FormView(frame, create,
                create ? frame.newUrl() : frame.operativeUrl(operative.getId()) + "/edit",
                create ? frame.listUrl() : frame.operativeUrl(operative.getId()),
                create ? null : operative.getId().toString(),
                create ? null : ownerOf(operative),
                create ? null : status(operative),
                create ? null : t.date(operative.getCreated()),
                create ? null : t.date(operative.getModified()),
                create ? null : (operative.isRetired() ? t.date(operative.getDeleted()) : t.text("operative.none")),
                !create && operative.isRetired(),
                values.name(), cosms, values.occupation(), values.portraitUrl(),
                create ? null : PortraitUrls.resolve(operative.getPortraitUrl(), frame.ctx()),
                values.description(), values.xp(), values.notes(), caller.isPrivileged(), historyEntry,
                create ? null : frame.operativeUrl(operative.getId()) + "/history", errors, nameError,
                // The version the form was opened with goes back hidden; a submitted form keeps its own (to-do 37).
                create ? null : values.version());
    }

    /**
     * The factions that a new operative can join (ADR-043); the faction cannot be changed later.
     *
     * @param selected the submitted faction; {@code null} selects the default faction, whatever faction is shown.
     * @return the select box.
     */
    public List<Option> factionChoices(final String selected) {
        String preset = selected == null ? factions.defaultFaction() : selected;
        UnaryOperator<String> label = factions.labels(t);
        return factions.choices(List.of()).stream()
                .map(slug -> new Option(slug, label.apply(slug), slug.equals(preset))).toList();
    }

    /**
     * The page that assigns an operative to another owner (ADR-041). The candidates are shown by the name and the user
     * name of their profile to ORGA, JUDGE, and ADMIN, the only users of the page (ADR-056).
     *
     * @param frame        the layout data.
     * @param operative    the operative.
     * @param candidates   the active user profiles with the role HANDLER.
     * @param selected     the chosen profile to show again; {@code null} for none.
     * @param historyEntry the submitted text of the history entry; {@code null} for the default text.
     * @param errors       the localized errors.
     * @param ownerError   the localized error of the owner field; {@code null} for none.
     * @return the page.
     */
    public AssignOwnerView assignOwner(final Frame frame, final Operative operative, final List<UserProfile> candidates,
                                       final String selected, final String historyEntry, final List<String> errors,
                                       final String ownerError) {
        String base = frame.operativeUrl(operative.getId());
        List<Option> options = candidates.stream()
                .map(profile -> new Option(profile.getId().toString(),
                        profile.getName() + " (" + profile.getUserName() + ")",
                        profile.getId().toString().equals(selected)))
                .toList();
        return new AssignOwnerView(frame, operative.getId().toString(), operative.getName(), base + "/owner", base,
                options, historyEntry != null ? historyEntry
                : history.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.OWNER_ASSIGNED),
                errors, ownerError);
    }

    /**
     * @param request        the current request.
     * @param operative      the operative whose history is shown.
     * @param caller         the reader.
     * @param filter         the type filter; {@code null} for all types.
     * @param includeDeleted whether deleted entries are listed.
     * @param entries        the entries the caller may read (zero based page).
     * @param addTypes       the types the caller may add.
     * @param data           the text to show again in the add form; {@code null} for none.
     * @param errors         the localized errors of the add form with their inputs.
     * @return the history fragment.
     */
    public HistoryView history(final HttpServletRequest request, final Operative operative,
                               final OperativeCaller caller, final HistoryType filter, final boolean includeDeleted,
                               final Page<HistoryEntry> entries, final Set<HistoryType> addTypes, final String data,
                               final List<HistoryForm.Error> errors) {
        // A frozen operative takes manual entries of ADMIN, JUDGE, and ORGA only, so nobody else gets the form (ADR-041).
        Set<HistoryType> types = OperativeVisibility.canAddHistory(operative, caller) ? addTypes : Set.of();
        return history(request, request.getContextPath() + Frame.OPERATIVES + "/" + operative.getId() + "/history",
                caller, filter, includeDeleted, entries, types, data, errors);
    }

    /**
     * The history fragment of any data object (ADR-053).
     *
     * @param request        the current request.
     * @param url            the URL of the fragment, context path included.
     * @param caller         the reader.
     * @param filter         the type filter; {@code null} for all types.
     * @param includeDeleted whether deleted entries are listed.
     * @param entries        the entries the caller may read (zero based page).
     * @param addTypes       the types the caller may add.
     * @param data           the text to show again in the add form; {@code null} for none.
     * @param errors         the localized errors of the add form with their inputs.
     * @return the history fragment.
     */
    public HistoryView history(final HttpServletRequest request, final String url, final OperativeCaller caller,
                               final HistoryType filter, final boolean includeDeleted,
                               final Page<HistoryEntry> entries, final Set<HistoryType> addTypes, final String data,
                               final List<HistoryForm.Error> errors) {
        List<HistoryOption> types = new ArrayList<>();
        types.add(new HistoryOption("", t.text("history.filter.all"), filter == null));
        Arrays.stream(HistoryType.values())
                .forEach(type -> types.add(new HistoryOption(type.getSlug(), typeLabel(type), type == filter)));
        // ORGA, JUDGE, and ADMIN find a user profile by its UUID in the profile list (ADR-064).
        String profileSearch = OperativeVisibility.canAssignOwner(null, caller)
                ? request.getContextPath() + Frame.USER_PROFILES + "?text=" : null;
        List<HistoryRow> rows = entries.content().stream().map(entry -> HistoryRow.builder()
                .date(t.date(entry.getCreated())).type(typeLabel(entry.getType())).author(entry.getCreatorName())
                .parts(OwnerChangeText.partsOf(entry, profileSearch)).deleted(entry.getDeleted() != null)
                .changesUrl(entry.getRevision() == null ? null : url + "/" + entry.getId() + "/changes").build()).toList();
        return HistoryView.builder().id(HISTORY_ID).t(HistoryTexts.forLocale(t.locale())).url(url)
                .filter(new HistoryFilter(types, DeletedEntries.mayInclude(caller), includeDeleted))
                .form(addTypes.isEmpty() ? null : historyForm(request, addTypes, data, errors)).rows(rows)
                .paging(HistoryPaging.of(entries.page() + 1, entries.totalPages(),
                        number -> historyUrl(url, filter, includeDeleted, number))).build();
    }

    private HistoryForm historyForm(final HttpServletRequest request, final Set<HistoryType> types, final String data,
                                    final List<HistoryForm.Error> errors) {
        CsrfViewModel csrf = CsrfViewModel.fromRequest(request);
        return HistoryForm.builder().typeName("type")
                .types(types.stream().map(type -> new HistoryOption(type.getSlug(), typeLabel(type), false)).toList())
                .maxLength(HistoryEntry.MAX_DATA_LENGTH).csrfName(csrf == null ? null : csrf.parameterName())
                .csrfToken(csrf == null ? null : csrf.token()).data(data).errors(errors).build();
    }

    private static String versionOf(final Operative operative) {
        return operative.getVersion() == null ? null : operative.getVersion().toString();
    }

    private String typeLabel(final HistoryType type) {
        return t.text("history.type." + type.getSlug());
    }

    private static String historyUrl(final String url, final HistoryType filter, final boolean includeDeleted,
                                     final int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(url);
        if (filter != null) {
            builder.queryParam("type", filter.getSlug());
        }
        if (includeDeleted) {
            builder.queryParam("includeDeleted", true);
        }
        return builder.queryParam("page", page).toUriString();
    }

    /**
     * @param frame the layout data.
     * @param title the message key of the headline.
     * @param text  the message key of the explanation.
     * @return an error page.
     */
    public ErrorView error(final Frame frame, final String title, final String text) {
        return new ErrorView(frame, title, text, frame.listUrl());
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
                operative.getNotes(), null, versionOf(operative));
    }

    /**
     * @return the default values of the form to register a new operative.
     */
    public static OperativeFormInput defaults() {
        return new OperativeFormInput(null, Operative.CORE_EARTH, null, null, null, "0", null, null, null);
    }
}
