/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialApiErrors;
import de.paladinsinn.torg.codex.api.security.CodexSignIns;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartRequest;
import org.springframework.web.servlet.View;
import org.springframework.web.util.UriUtils;
import org.springframework.web.util.WebUtils;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Admin browser surface of the editorial catalog (ADR-020, ADR-025, ADR-026, ADR-034) for all 17 categories: search,
 * creation and edit forms with typed fields and full source, explicit save and a CSRF-protected, server-rendered
 * "Simulated reader" preview, shown in its own tab and optionally in a separate window. References to other records
 * are searchable selects: small permitted sets are rendered into the page, larger ones load {@code <option>} pages
 * from {@code GET …/options/{field}} using the shared choice rules. Relationships, on collections and on their
 * members (FR-019), show the current members within the editor's grants as selected options and
 * post the complete selection, which becomes the explicit UUID delta of the shared rules; without JavaScript the
 * search re-renders the page with the draft through a CSRF-protected {@code POST …/relations}. Hidden member IDs are
 * never serialized. Markdown fields offer DRM marker insertion for the publications the editor may write and guided
 * Codex links to records the editor may read ({@code GET …/{area}/links}); the preview takes request-local ownership
 * switches ({@value EditorialForms#OWNED}) that the shared preview rules accept only for publications the authorized
 * draft uses, and that are never part of a save. Every request goes through the shared {@link EditorialCatalog}
 * rules; drafts are only echoed back while the editor is still authorized for the record, and a missing or
 * out-of-scope record shows no draft. Rejected saves and previews mark the controls their diagnostics are tied to,
 * with the safe message directly below each control, and keep the summary at the top (FR-021). Outcomes use the
 * status mapping shared with the admin API; when the authorization service is unavailable the page fails closed
 * with {@code 503} and without the draft.
 */
@Controller
@RequiredArgsConstructor
public class EditorialCatalogController {
    private static final String BASE = "/admin/catalog/";
    private static final String MODEL = "page";
    private static final String EDIT = "admin/pages/catalogEdit";
    private static final String NOT_FOUND = "admin/pages/catalogNotFound";
    private static final String DENIED = "admin/pages/catalogDenied";
    private static final String UNAVAILABLE = "admin/pages/catalogUnavailable";
    private static final int CHOICES = EditorialCatalog.MAX_PAGE_SIZE;
    private static final int RESULTS = EditorialCatalog.DEFAULT_PAGE_SIZE;
    private static final String PUBLICATIONS = "publications";
    private static final String RELATIONS = "/relations";
    private static final String OPTIONS = "/options/";
    private static final String OPTIONS_FRAGMENT = "admin/fragments/editorialOptions";
    private static final String PREVIEW_WINDOW = "admin/pages/previewWindow";
    private static final String NO_STORE = "no-store";
    private static final String FILES_LOST = "Your browser cannot keep the chosen image files. Choose them again.";
    private static final String PROBLEM_FRAGMENT = "admin/fragments/editorialRelationshipProblem";
    private static final String LINKS_FRAGMENT = "admin/fragments/editorialLinkChoices";
    private static final String PREVIEW_FRAGMENT = "admin/fragments/editorialPreview";
    private final EditorialCatalog catalog;
    private final EditorialPreview previews;
    private final EditorialChrome chromes;
    private final EditorialImageUploads uploads;

    /**
     * The home of the admin surface: an admin lands on the list of the user profiles, an editor on the catalog.
     *
     * @param authentication the signed-in user.
     * @param profilePages   the path of the profile pages of torg-security.
     * @return the redirect to the home of the user.
     */
    @GetMapping({"/admin", "/admin/"})
    public String home(final Authentication authentication,
                       @Value("${torg.security.web.base-path:/user-profile}") final String profilePages) {
        return CodexSignIns.admin(authentication) ? "redirect:" + profilePages : home();
    }

    /**
     * @return the redirect to the editorial catalog, the home of an editor.
     */
    public String home() {
        return "redirect:" + BASE + CatalogArea.SPELL.slug();
    }

    @GetMapping(BASE + "{area}")
    public String list(@PathVariable String area, @RequestParam(name = "q", required = false) String query,
                       @RequestParam(defaultValue = "0") int offset, Model model, HttpServletRequest request,
                       HttpServletResponse response) {
        try {
            var page = catalog.search(area, query, Math.max(offset, 0), EditorialCatalog.DEFAULT_PAGE_SIZE);
            String q = query == null ? "" : query;
            String next = page.nextOffset() == null ? null : BASE + area + "?q="
                    + UriUtils.encodeQueryParam(q, StandardCharsets.UTF_8) + "&offset=" + page.nextOffset();
            model.addAttribute(MODEL, new EditorialViews.ListPage(chrome(label(area), area, request), area, label(area),
                    q, page.items().stream().map(hit -> new EditorialViews.Hit(hit.id(), hit.name(), BASE + area + "/"
                            + hit.id())).toList(), next));
            return "admin/pages/catalogList";
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
    }

    @GetMapping(BASE + "{area}/new")
    public String creation(@PathVariable String area, Model model, HttpServletRequest request,
                           HttpServletResponse response) {
        try {
            model.addAttribute(MODEL, creationPage(area, null, List.of(), null, request));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return failure(failure, model, request, response);
        }
    }

    @PostMapping(BASE + "{area}")
    public String create(@PathVariable String area, @RequestParam MultiValueMap<String, String> form, Model model,
                         HttpServletRequest request, HttpServletResponse response) {
        try {
            var record = catalog.create(area, EditorialForms.change(form, catalog.fields(area, null)));
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + BASE + area + "/" + record.summary().id();
        } catch (EditorialCatalogException failure) {
            if (failure.reason() == EditorialCatalogException.Reason.UNAVAILABLE) {
                return unavailable(model, request, response);
            }
            try {
                var message = new EditorialViews.Message("danger", failure.getMessage(), problems(failure));
                model.addAttribute(MODEL, EditorialForms.mark(creationPage(area, form, List.of(message), null, request),
                        failure.issues()));
            } catch (EditorialCatalogException lost) {
                return failure(lost, model, request, response);
            }
            response.setStatus(status(failure).value());
            return EDIT;
        }
    }

    @PostMapping(BASE + "{area}/preview")
    public String previewCreation(@PathVariable String area, @RequestParam MultiValueMap<String, String> form,
                                  @RequestHeader(name = "HX-Request", required = false) String htmx, Model model,
                                  HttpServletRequest request, HttpServletResponse response) {
        Rendered rendered;
        try {
            rendered = render(area, null, form, response);
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
        if (htmx != null) {
            model.addAttribute("preview", rendered.preview());
            return PREVIEW_FRAGMENT;
        }
        try {
            model.addAttribute(MODEL, EditorialForms.mark(creationPage(area, form, List.of(), rendered.preview(),
                    request), rendered.issues()));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return failure(failure, model, request, response);
        }
    }

    /**
     * The creation draft's preview rendered into a separate browser window (ADR-034): the same authorized preview
     * operation, shown without the form and never cached.
     */
    @PostMapping(BASE + "{area}/preview/window")
    public String previewCreationWindow(@PathVariable String area, @RequestParam MultiValueMap<String, String> form,
                                        Model model, HttpServletRequest request, HttpServletResponse response) {
        return window(area, null, form, new Exchange(model, request, response));
    }

    @GetMapping(BASE + "{area}/{id}")
    public String edit(@PathVariable String area, @PathVariable UUID id,
                       Model model, HttpServletRequest request, HttpServletResponse response) {
        try {
            var record = catalog.read(area, id);
            model.addAttribute(MODEL, page(record, null, List.of(), false,
                    null, request));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
    }

    /**
     * Saves the texts and the images of the record in one change. The form of a record with images is a multipart form:
     * the chosen files are stored first and the record refers to them in the same change, so one save makes one revision
     * and one event. If the record refuses the change, the new images are deleted again and the form keeps the texts;
     * the browser cannot keep the chosen files, so the message says so.
     */
    @PostMapping(BASE + "{area}/{id}")
    public String save(@PathVariable String area, @PathVariable UUID id,
                       @RequestParam MultiValueMap<String, String> form, Model model,
                       HttpServletRequest request, HttpServletResponse response) {
        var files = files(request);
        var stored = EditorialImageUploads.Uploads.NONE;
        try {
            var fields = catalog.fields(area, id);
            // The read checks the scope of the record before any file is stored.
            var saved = catalog.read(area, id).values();
            stored = uploads.collect(SecurityContextHolder.getContext().getAuthentication(), fields, files, form);
            var change = EditorialForms.change(form, fields, saved);
            Map<String, Object> values = new LinkedHashMap<>(change.values());
            values.putAll(stored.values());
            catalog.update(area, id, new EditorialCatalog.Change(values, change.relationships()));
            // Post/Redirect/Get with 303 so a reload never resubmits the save.
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + BASE + area + "/" + id;
        } catch (EditorialCatalogException failure) {
            uploads.discard(stored);
            return retry(area, id, form, failure, new Exchange(model, request, response),
                    files.values().stream().anyMatch(file -> !file.isEmpty()));
        } catch (RuntimeException failure) {
            uploads.discard(stored);
            throw failure;
        }
    }

    /** The file parts of the form; a form without files has none. */
    private static Map<String, MultipartFile> files(HttpServletRequest request) {
        MultipartRequest multipart = WebUtils.getNativeRequest(request, MultipartRequest.class);
        return multipart == null ? Map.of() : multipart.getFileMap();
    }

    @PostMapping(BASE + "{area}/{id}/preview")
    public String preview(@PathVariable String area, @PathVariable UUID id,
                          @RequestParam MultiValueMap<String, String> form,
                          @RequestHeader(name = "HX-Request", required = false) String htmx, Model model,
                          HttpServletRequest request, HttpServletResponse response) {
        Rendered rendered;
        try {
            rendered = render(area, id, form, response);
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
        if (htmx != null) {
            model.addAttribute("preview", rendered.preview());
            return PREVIEW_FRAGMENT;
        }
        try {
            var record = catalog.read(area, id);
            model.addAttribute(MODEL, EditorialForms.mark(page(record, form, List.of(), false, rendered.preview(), request), rendered.issues()));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
    }

    /**
     * The record draft's preview rendered into a separate browser window (ADR-034): the same authorized preview
     * operation, shown without the form and never cached.
     */
    @PostMapping(BASE + "{area}/{id}/preview/window")
    public String previewWindow(@PathVariable String area, @PathVariable UUID id,
                                @RequestParam MultiValueMap<String, String> form, Model model,
                                HttpServletRequest request, HttpServletResponse response) {
        return window(area, id, form, new Exchange(model, request, response));
    }

    /**
     * A rendered or refused preview.
     * @param preview the preview to show
     * @param issues diagnostics of a refused preview, for marking the form's controls
     */
    private record Rendered(EditorialViews.Preview preview, List<EditorialCatalog.Issue> issues) {
    }

    /**
     * Renders the draft through the shared preview rules. A refused draft yields its safe reasons and sets the
     * response status; a missing record or unavailable authorization is thrown, so no draft is echoed.
     */
    private Rendered render(String area, UUID id, MultiValueMap<String, String> form, HttpServletResponse response) {
        List<EditorialCatalog.Field> fields = List.of();
        try {
            fields = catalog.fields(area, id);
            Map<String, Object> saved = id == null ? Map.of() : catalog.read(area, id).values();
            return new Rendered(EditorialForms.preview(previews.preview(area, id,
                    EditorialForms.change(form, fields, saved), EditorialForms.owned(form))), List.of());
        } catch (EditorialCatalogException failure) {
            if (failure.reason() == EditorialCatalogException.Reason.NOT_FOUND
                    || failure.reason() == EditorialCatalogException.Reason.UNAVAILABLE) {
                throw failure;
            }
            response.setStatus(status(failure).value());
            return new Rendered(unavailable(failure, fields), failure.issues());
        }
    }

    private String window(String area, UUID id, MultiValueMap<String, String> form, Exchange exchange) {
        exchange.response().setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        try {
            var rendered = render(area, id, form, exchange.response());
            exchange.model().addAttribute(MODEL, new EditorialViews.PreviewWindow(chrome("Preview", exchange.request()),
                    rendered.preview()));
            return PREVIEW_WINDOW;
        } catch (EditorialCatalogException failure) {
            return lost(failure, exchange.model(), exchange.request(), exchange.response());
        }
    }

    /** Without JavaScript: re-renders the creation form with the draft and the submitted relationship searches. */
    @PostMapping(BASE + "{area}" + RELATIONS)
    public String searchCreation(@PathVariable String area, @RequestParam MultiValueMap<String, String> form,
                                 Model model, HttpServletRequest request, HttpServletResponse response) {
        try {
            model.addAttribute(MODEL, creationPage(area, form, List.of(), null, request));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return failure(failure, model, request, response);
        }
    }

    /** Without JavaScript: re-renders the edit form with the draft and the submitted relationship searches. */
    @PostMapping(BASE + "{area}/{id}" + RELATIONS)
    public String search(@PathVariable String area, @PathVariable UUID id,
                         @RequestParam MultiValueMap<String, String> form, Model model, HttpServletRequest request,
                         HttpServletResponse response) {
        try {
            var record = catalog.read(area, id);
            model.addAttribute(MODEL, page(record, form,
                    List.of(), false, null, request));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
    }

    /**
     * One page of the options of a reference field as {@code <option>} elements for the searchable selects
     * (ADR-034), using the shared choice rules: only records the editor may choose, checked before paging. The value
     * of an option is what the form posts: the record UUID for relationships, otherwise the reference key (slug,
     * Codex ID or UUID). Nothing is written, so no CSRF token is needed.
     */
    @GetMapping(BASE + "{area}" + OPTIONS + "{field}")
    public String options(@PathVariable String area, @PathVariable String field,
                          @RequestParam(name = "record", required = false) UUID record,
                          @RequestParam(name = "q", required = false) String query,
                          @RequestParam(name = "offset", required = false) String offset, Model model,
                          HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        try {
            var descriptor = catalog.fields(area, record).stream()
                    .filter(candidate -> candidate.key().equals(field) && candidate.mutable() && reference(candidate))
                    .findFirst().orElseThrow(() -> EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(
                            "field", "unknown-field", "Choose a reference field of the category."))));
            int start = offset(offset);
            var page = catalog.choices(area, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP,
                    record, field, query, start, RESULTS));
            model.addAttribute("options", new EditorialViews.Options(page.items().stream().map(choice ->
                    option(descriptor, choice)).toList(), page.nextOffset()));
            return OPTIONS_FRAGMENT;
        } catch (EditorialCatalogException failure) {
            response.setStatus(status(failure).value());
            model.addAttribute("message", failure.reason() == EditorialCatalogException.Reason.INVALID
                    ? failure.getMessage() : "The search is unavailable. Reload the entry to continue editing.");
            return PROBLEM_FRAGMENT;
        }
    }

    /**
     * One page of guided Codex link targets of a category as an htmx fragment: only records the editor may read,
     * each with the complete reference to insert. Nothing is written, so no CSRF token is needed.
     */
    @GetMapping(BASE + "{area}/links")
    public String linkChoices(@PathVariable String area, @RequestParam(name = "q", required = false) String query,
                              Model model, HttpServletResponse response) {
        try {
            var page = catalog.choices(area, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.CODEX_LINK, null,
                    null, query, 0, RESULTS));
            model.addAttribute("links", new EditorialViews.Links(page.items().stream().map(choice ->
                    new EditorialViews.Option(choice.markupKey(), choice.name(), false)).toList(),
                    page.nextOffset() != null));
            return LINKS_FRAGMENT;
        } catch (EditorialCatalogException failure) {
            response.setStatus(status(failure).value());
            model.addAttribute("message", failure.reason() == EditorialCatalogException.Reason.INVALID
                    ? failure.getMessage() : "The search is unavailable. Reload the entry to continue editing.");
            return PROBLEM_FRAGMENT;
        }
    }

    /**
     * The current request's MVC context.
     * @param model view model
     * @param request request
     * @param response response
     */
    private record Exchange(Model model, HttpServletRequest request, HttpServletResponse response) {
    }

    private String retry(String area, UUID id, MultiValueMap<String, String> form, EditorialCatalogException failure,
                         Exchange exchange, boolean filesChosen) {
        if (failure.reason() == EditorialCatalogException.Reason.NOT_FOUND
                || failure.reason() == EditorialCatalogException.Reason.UNAVAILABLE) {
            return lost(failure, exchange.model(), exchange.request(), exchange.response());
        }
        EditorialCatalog.Record current;
        try {
            current = catalog.read(area, id);
        } catch (EditorialCatalogException lost) {
            return lost(lost, exchange.model(), exchange.request(), exchange.response());
        }
        exchange.response().setStatus(status(failure).value());
        var message = new EditorialViews.Message("danger", filesChosen
                ? failure.getMessage() + " " + FILES_LOST : failure.getMessage(), problems(failure));
        exchange.model().addAttribute(MODEL, EditorialForms.mark(page(current, form, List.of(message), false, null, exchange.request()),
                failure.issues()));
        return EDIT;
    }

    private EditorialViews.EditPage page(EditorialCatalog.Record record,
                                         MultiValueMap<String, String> draft, List<EditorialViews.Message> messages,
                                         boolean saved, EditorialViews.Preview preview, HttpServletRequest request) {
        String area = record.summary().area();
        UUID id = record.summary().id();
        var fields = catalog.fields(area, id);
        return new EditorialViews.EditPage(chrome(record.summary().name(), area, request), area, label(area), id,
                record.summary().name(), EditorialForms.inputs(fields, record.values(), draft,
                sources(area, fields, id), searches(area, fields, id, draft), this::label, authoring(area, fields)),
                messages, saved, preview);
    }

    private EditorialViews.EditPage creationPage(String area, MultiValueMap<String, String> draft,
                                                 List<EditorialViews.Message> messages, EditorialViews.Preview preview,
                                                 HttpServletRequest request) {
        var fields = catalog.fields(area, null);
        String title = "New " + singular(area);
        return new EditorialViews.EditPage(chrome(title, area, request), area, label(area), null, title,
                EditorialForms.inputs(fields, catalog.initialValues(area), draft, sources(area, fields, null),
                        searches(area, fields, null, draft), this::label, authoring(area, fields)),
                messages, false, preview);
    }

    /** Whether a field references other records, directly or in a column of its rows. */
    private static boolean reference(EditorialCatalog.Field field) {
        return field.relationship() || field.kind() == EditorialCatalog.Kind.REFERENCE
                || field.children().stream().anyMatch(child -> child.kind() == EditorialCatalog.Kind.REFERENCE);
    }

    /**
     * Options of every editable reference field (ADR-034): the publications the editor may assign and the cosms are
     * rendered into the page, larger categories are searched while typing.
     */
    private Map<String, EditorialViews.Source> sources(String area, List<EditorialCatalog.Field> fields, UUID record) {
        Map<String, EditorialViews.Source> sources = new LinkedHashMap<>();
        for (var field : fields) {
            if (!field.mutable() || field.relationship() || !reference(field)) {
                continue;
            }
            if (PUBLICATIONS.equals(field.targetArea())) {
                sources.put(field.key(), new EditorialViews.Source(assignable(area, record), null));
            } else if (CatalogArea.COSM.slug().equals(field.targetArea())) {
                sources.put(field.key(), new EditorialViews.Source(catalog.choices(area,
                        new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, record, field.key(),
                                null, 0, CHOICES)).items().stream().map(choice -> new EditorialViews.Option(
                        choice.markupKey(), choice.name(), false)).toList(), null));
            } else {
                sources.put(field.key(), new EditorialViews.Source(List.of(), remote(area, field.key(), record)));
            }
        }
        return sources;
    }

    private static String remote(String area, String field, UUID record) {
        return BASE + area + OPTIONS + field + (record == null ? "" : "?record=" + record);
    }

    /** Publications the editor may assign. */
    private List<EditorialViews.Option> assignable(String area, UUID record) {
        return catalog.choices(area, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.ASSIGNMENT, record, null,
                null, 0, CHOICES)).items().stream()
                .map(choice -> new EditorialViews.Option(choice.markupKey(), publication(choice), false)).toList();
    }

    private static String publication(EditorialCatalog.Summary choice) {
        return choice.name() + " (" + choice.markupKey() + ")";
    }

    /** An option of a searched reference field: the posted value and the label of the choice. */
    private static EditorialViews.Option option(EditorialCatalog.Field field, EditorialCatalog.Summary choice) {
        if (field.relationship()) {
            return new EditorialViews.Option(choice.id().toString(), choice.name(), false);
        }
        return new EditorialViews.Option(choice.markupKey(), PUBLICATIONS.equals(field.targetArea())
                ? publication(choice) : choice.name(), false);
    }

    /**
     * Guided markup of editable Markdown fields: the publications the editor may name in a DRM condition and the
     * categories of Codex link targets. The record itself was already authorized when it was read.
     */
    private EditorialViews.Authoring authoring(String area, List<EditorialCatalog.Field> fields) {
        boolean markdown = fields.stream().anyMatch(field -> field.kind() == EditorialCatalog.Kind.MARKDOWN
                && field.mutable());
        if (!markdown) {
            return EditorialViews.Authoring.NONE;
        }
        var markers = catalog.choices(area, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.DRM_MARKER,
                null, null, null, 0, CHOICES)).items().stream()
                .map(choice -> new EditorialViews.Option(choice.markupKey(), publication(choice), false)).toList();
        var links = Arrays.stream(CatalogArea.values()).filter(candidate -> candidate.productBoundType().isPresent())
                .map(candidate -> new EditorialViews.Option(candidate.slug(), candidate.displayName(),
                        candidate.slug().equals(area))).toList();
        return new EditorialViews.Authoring(markers, links);
    }

    /**
     * Search state of every editable relationship field: the option endpoint of the enhanced select and, for a
     * search submitted without JavaScript, the page of eligible records it found.
     */
    private Map<String, EditorialViews.Search> searches(String area, List<EditorialCatalog.Field> fields, UUID record,
                                                        MultiValueMap<String, String> draft) {
        Map<String, EditorialViews.Search> searches = new LinkedHashMap<>();
        String fallback = BASE + area + (record == null ? "" : "/" + record) + RELATIONS;
        for (var field : fields) {
            if (!field.relationship() || !field.mutable()) {
                continue;
            }
            String name = EditorialForms.RELATIONSHIPS + field.key();
            List<EditorialViews.Option> results = List.of();
            Integer next = null;
            if (draft != null && (draft.containsKey(name + EditorialForms.QUERY)
                    || draft.containsKey(name + EditorialForms.OFFSET))) {
                var page = catalog.choices(area, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP,
                        record, field.key(), draft.getFirst(name + EditorialForms.QUERY),
                        offset(draft.getFirst(name + EditorialForms.OFFSET)), RESULTS));
                results = page.items().stream().map(choice -> option(field, choice)).toList();
                next = page.nextOffset();
            }
            searches.put(field.key(), new EditorialViews.Search(results, next, remote(area, field.key(), record),
                    fallback));
        }
        return searches;
    }

    /** The name of a referenced record the editor may read, or nothing for keys, unknown and inaccessible records. */
    private Optional<String> label(String targetArea, String value) {
        try {
            return Optional.of(catalog.read(targetArea, UUID.fromString(value)).summary().name());
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        } catch (EditorialCatalogException failure) {
            if (failure.reason() == EditorialCatalogException.Reason.UNAVAILABLE) {
                throw failure;
            }
            return Optional.empty();
        }
    }

    private static int offset(String submitted) {
        try {
            return submitted == null ? 0 : Math.max(Integer.parseInt(submitted.strip()), 0);
        } catch (NumberFormatException malformed) {
            return 0;
        }
    }

    private String failure(EditorialCatalogException failure, Model model, HttpServletRequest request,
                           HttpServletResponse response) {
        if (failure.reason() != EditorialCatalogException.Reason.DENIED) {
            return lost(failure, model, request, response);
        }
        response.setStatus(HttpStatus.FORBIDDEN.value());
        model.addAttribute(MODEL, chrome("Not allowed", request));
        return DENIED;
    }

    /** A record that cannot be shown: missing or out of scope, or permissions that cannot be checked; no draft is echoed. */
    private String lost(EditorialCatalogException failure, Model model, HttpServletRequest request,
                        HttpServletResponse response) {
        if (failure.reason() == EditorialCatalogException.Reason.UNAVAILABLE) {
            return unavailable(model, request, response);
        }
        return notFound(model, request, response);
    }

    private String unavailable(Model model, HttpServletRequest request, HttpServletResponse response) {
        response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        model.addAttribute(MODEL, chrome("Temporarily unavailable", request));
        return UNAVAILABLE;
    }

    private String notFound(Model model, HttpServletRequest request, HttpServletResponse response) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        model.addAttribute(MODEL, chrome("Not found", request));
        return NOT_FOUND;
    }

    private EditorialViews.Chrome chrome(String title, HttpServletRequest request) {
        return chromes.of(title, request);
    }

    private EditorialViews.Chrome chrome(String title, String area, HttpServletRequest request) {
        return chromes.of(title, area, request);
    }

    /** A refused preview with its safe reasons, those tied to a form control also for marking the control. */
    private static EditorialViews.Preview unavailable(EditorialCatalogException failure,
                                                      List<EditorialCatalog.Field> fields) {
        return EditorialViews.Preview.unavailable(problems(failure), EditorialForms.fieldProblems(fields,
                failure.issues()));
    }

    private static List<String> problems(EditorialCatalogException failure) {
        return failure.issues().stream().map(EditorialForms::detail).toList();
    }

    private static HttpStatus status(EditorialCatalogException failure) {
        return EditorialApiErrors.status(failure.reason());
    }

    // javabugs:S2259: every caller passes the path variable {area}, which Spring never binds to null. The analyser
    // infers null only from the null branch inside CatalogArea.fromPathSegment.
    @SuppressWarnings("javabugs:S2259")
    private static String label(String area) {
        return CatalogArea.fromPathSegment(area).map(CatalogArea::displayName)
                .orElse(area.toUpperCase(Locale.ROOT));
    }

    private static String singular(String area) {
        return CatalogArea.fromPathSegment(area).map(CatalogArea::singularName).orElse("entry");
    }
}
