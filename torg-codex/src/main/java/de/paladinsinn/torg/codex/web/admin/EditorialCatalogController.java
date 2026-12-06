package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialApiErrors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Admin browser surface of the editorial catalog (ADR-020, ADR-025, ADR-026) for all 17 categories: search,
 * creation and edit forms with typed fields and full source, explicit save and a CSRF-protected, server-rendered
 * "Simulated reader" preview. Relationships, on collections and on their members (FR-019), show the current
 * members the editor may read as labels, with explicit remove controls only for editable ones, and offer additions
 * through a server-side name search over all eligible, permitted records: htmx loads result pages from
 * {@code GET …/relations/{field}} using the shared choice rules, and without JavaScript the search re-renders the
 * page with the draft through a CSRF-protected {@code POST …/relations}. Hidden member IDs are never serialized.
 * Markdown fields offer DRM marker insertion for the publications the editor may write and guided Codex links to
 * records the editor may read ({@code GET …/{area}/links}); the preview takes request-local ownership switches
 * ({@value EditorialForms#OWNED}) that the shared preview rules accept only for publications the authorized draft
 * uses, and that are never part of a save. Every request goes through the shared {@link EditorialCatalog} rules; drafts are
 * only echoed back while the editor is still authorized for the record, and a missing or out-of-scope record
 * shows no draft. Rejected saves and previews mark the controls their diagnostics are tied to, with the safe message
 * directly below each control, and keep the summary at the top (FR-021). Outcomes use the status mapping shared with
 * the admin API; when the authorization service is
 * unavailable the page fails closed with {@code 503} and without the draft.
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
    private static final Pattern REVISION = Pattern.compile("0|[1-9][0-9]{0,18}");
    private static final int CHOICES = EditorialCatalog.MAX_PAGE_SIZE;
    private static final int RESULTS = EditorialCatalog.DEFAULT_PAGE_SIZE;
    private static final String RELATIONS = "/relations";
    private static final String RESULTS_FRAGMENT = "admin/fragments/editorialRelationshipChoices";
    private static final String PROBLEM_FRAGMENT = "admin/fragments/editorialRelationshipProblem";
    private static final String LINKS_FRAGMENT = "admin/fragments/editorialLinkChoices";
    private static final String PREVIEW_FRAGMENT = "admin/fragments/editorialPreview";
    private final EditorialCatalog catalog;
    private final EditorialPreview previews;
    private final EditorialChrome chromes;

    @GetMapping({"/admin", "/admin/"})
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
            model.addAttribute(MODEL, new EditorialViews.ListPage(chrome(label(area), request), area, label(area), q,
                    page.items().stream().map(hit -> new EditorialViews.Hit(hit.id(), hit.name(), BASE + area + "/" + hit.id()))
                            .toList(), next, areas(area)));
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
            return "redirect:" + BASE + area + "/" + record.summary().id() + "?saved=1";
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
        EditorialViews.Preview preview;
        List<EditorialCatalog.Field> fields = List.of();
        List<EditorialCatalog.Issue> issues = List.of();
        try {
            fields = catalog.fields(area, null);
            preview = EditorialForms.preview(previews.preview(area, null, EditorialForms.change(form, fields),
                    EditorialForms.owned(form)));
        } catch (EditorialCatalogException failure) {
            if (failure.reason() == EditorialCatalogException.Reason.NOT_FOUND
                    || failure.reason() == EditorialCatalogException.Reason.UNAVAILABLE) {
                return lost(failure, model, request, response);
            }
            response.setStatus(status(failure).value());
            issues = failure.issues();
            preview = unavailable(failure, fields);
        }
        if (htmx != null) {
            model.addAttribute("preview", preview);
            return PREVIEW_FRAGMENT;
        }
        try {
            model.addAttribute(MODEL, EditorialForms.mark(creationPage(area, form, List.of(), preview, request), issues));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return failure(failure, model, request, response);
        }
    }

    @GetMapping(BASE + "{area}/{id}")
    public String edit(@PathVariable String area, @PathVariable UUID id,
                       @RequestParam(name = "saved", required = false) String saved, Model model,
                       HttpServletRequest request, HttpServletResponse response) {
        try {
            var record = catalog.read(area, id);
            List<EditorialViews.Message> messages = saved == null ? List.of()
                    : List.of(new EditorialViews.Message("success", "Saved.", List.of()));
            model.addAttribute(MODEL, page(record, String.valueOf(record.revision()), null, messages, saved != null,
                    null, request));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
    }

    @PostMapping(BASE + "{area}/{id}")
    public String save(@PathVariable String area, @PathVariable UUID id,
                       @RequestParam MultiValueMap<String, String> form, Model model,
                       HttpServletRequest request, HttpServletResponse response) {
        String revision = form.getFirst(EditorialForms.REVISION);
        try {
            if (revision == null || !REVISION.matcher(revision).matches()) {
                throw EditorialCatalogException.stale();
            }
            var change = EditorialForms.change(form, catalog.fields(area, id));
            catalog.update(area, id, Long.parseLong(revision), change);
            // Post/Redirect/Get with 303 so a reload never resubmits the save.
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + BASE + area + "/" + id + "?saved=1";
        } catch (EditorialCatalogException failure) {
            return retry(area, id, form, failure, new Exchange(model, request, response));
        }
    }

    @PostMapping(BASE + "{area}/{id}/preview")
    public String preview(@PathVariable String area, @PathVariable UUID id,
                          @RequestParam MultiValueMap<String, String> form,
                          @RequestHeader(name = "HX-Request", required = false) String htmx, Model model,
                          HttpServletRequest request, HttpServletResponse response) {
        EditorialViews.Preview preview;
        List<EditorialCatalog.Field> fields = List.of();
        List<EditorialCatalog.Issue> issues = List.of();
        try {
            fields = catalog.fields(area, id);
            var change = EditorialForms.change(form, fields);
            preview = EditorialForms.preview(previews.preview(area, id, change, EditorialForms.owned(form)));
        } catch (EditorialCatalogException failure) {
            if (failure.reason() == EditorialCatalogException.Reason.NOT_FOUND
                    || failure.reason() == EditorialCatalogException.Reason.UNAVAILABLE) {
                return lost(failure, model, request, response);
            }
            response.setStatus(status(failure).value());
            issues = failure.issues();
            preview = unavailable(failure, fields);
        }
        if (htmx != null) {
            model.addAttribute("preview", preview);
            return PREVIEW_FRAGMENT;
        }
        String revision = form.getFirst(EditorialForms.REVISION);
        try {
            var record = catalog.read(area, id);
            model.addAttribute(MODEL, EditorialForms.mark(page(record, revision == null ? String.valueOf(record.revision())
                    : revision, form, List.of(), false, preview, request), issues));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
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
        String revision = form.getFirst(EditorialForms.REVISION);
        try {
            var record = catalog.read(area, id);
            model.addAttribute(MODEL, page(record, revision == null ? String.valueOf(record.revision()) : revision, form,
                    List.of(), false, null, request));
            return EDIT;
        } catch (EditorialCatalogException failure) {
            return lost(failure, model, request, response);
        }
    }

    /**
     * One page of the server-side relationship search as an htmx fragment, using the shared choice rules: only
     * eligible records the editor may change, checked before paging. Nothing is written, so no CSRF token is needed.
     */
    @GetMapping(BASE + "{area}" + RELATIONS + "/{field}")
    public String relationChoices(@PathVariable String area, @PathVariable String field,
                                  @RequestParam(name = "record", required = false) UUID record,
                                  @RequestParam MultiValueMap<String, String> params, Model model,
                                  HttpServletResponse response) {
        try {
            var descriptor = catalog.fields(area, record).stream()
                    .filter(candidate -> candidate.key().equals(field) && candidate.relationship() && candidate.mutable())
                    .findFirst().orElseThrow(() -> EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(
                            "field", "unknown-field", "Choose a relationship field of the category."))));
            String name = EditorialForms.RELATIONSHIPS + field;
            model.addAttribute("results", results(area, descriptor, record, params.getFirst(name + EditorialForms.QUERY),
                    offset(params.getFirst(name + EditorialForms.OFFSET)), Set.of()));
            return RESULTS_FRAGMENT;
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
                         Exchange exchange) {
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
        String revision = form.getFirst(EditorialForms.REVISION);
        var message = new EditorialViews.Message("danger", failure.getMessage(), problems(failure));
        exchange.model().addAttribute(MODEL, EditorialForms.mark(page(current, revision == null
                ? String.valueOf(current.revision()) : revision, form, List.of(message), false, null, exchange.request()),
                failure.issues()));
        return EDIT;
    }

    private EditorialViews.EditPage page(EditorialCatalog.Record record, String revision,
                                         MultiValueMap<String, String> draft, List<EditorialViews.Message> messages,
                                         boolean saved, EditorialViews.Preview preview, HttpServletRequest request) {
        String area = record.summary().area();
        var fields = catalog.fields(area, record.summary().id());
        Map<String, Object> values = record.values();
        return new EditorialViews.EditPage(chrome(record.summary().name(), request), area, label(area), record.summary().id(),
                record.summary().name(), revision, EditorialForms.inputs(fields, values, draft,
                assignable(area, fields, record.summary().id()), relations(area, fields, record.summary().id(), draft),
                authoring(area, fields)), messages, saved, preview);
    }

    private EditorialViews.EditPage creationPage(String area, MultiValueMap<String, String> draft,
                                                 List<EditorialViews.Message> messages, EditorialViews.Preview preview,
                                                 HttpServletRequest request) {
        var fields = catalog.fields(area, null);
        String title = "New " + singular(area);
        return new EditorialViews.EditPage(chrome(title, request), area, label(area), null, title, null,
                EditorialForms.inputs(fields, Map.of(), draft, assignable(area, fields, null),
                        relations(area, fields, null, draft), authoring(area, fields)),
                messages, false, preview);
    }

    /** Publications the editor may assign, offered only when the category has assignments. */
    private List<EditorialViews.Option> assignable(String area, List<EditorialCatalog.Field> fields, UUID record) {
        boolean assigned = fields.stream().anyMatch(field -> "publications".equals(field.key()) && field.mutable());
        if (!assigned) {
            return List.of();
        }
        return catalog.choices(area, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.ASSIGNMENT, record, null,
                null, 0, CHOICES)).items().stream()
                .map(choice -> new EditorialViews.Option(choice.markupKey(), choice.name() + " (" + choice.markupKey() + ")",
                        false)).toList();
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
                .map(choice -> new EditorialViews.Option(choice.markupKey(), choice.name() + " (" + choice.markupKey()
                        + ")", false)).toList();
        var links = Arrays.stream(CatalogArea.values()).filter(candidate -> candidate.productBoundType().isPresent())
                .map(candidate -> new EditorialViews.Option(candidate.slug(), candidate.displayName(),
                        candidate.slug().equals(area))).toList();
        return new EditorialViews.Authoring(markers, links);
    }

    /**
     * Search state of every editable relationship field: the page of the submitted search (or the first page) and
     * the draft's selections outside it, named only while the editor may still read them.
     */
    private Map<String, EditorialViews.Choices> relations(String area, List<EditorialCatalog.Field> fields, UUID record,
                                                          MultiValueMap<String, String> draft) {
        Map<String, EditorialViews.Choices> relations = new LinkedHashMap<>();
        for (var field : fields) {
            if (field.relationship() && field.mutable()) {
                String name = EditorialForms.RELATIONSHIPS + field.key();
                Set<String> added = draft == null ? Set.of()
                        : new LinkedHashSet<>(EditorialForms.filled(draft.get(name + EditorialForms.ADD)));
                var results = results(area, field, record, draft == null ? null : draft.getFirst(name + EditorialForms.QUERY),
                        draft == null ? 0 : offset(draft.getFirst(name + EditorialForms.OFFSET)), added);
                Set<String> offered = new HashSet<>();
                results.options().forEach(option -> offered.add(option.value()));
                List<EditorialViews.Option> selected = new ArrayList<>();
                added.stream().filter(id -> !offered.contains(id)).forEach(id -> selection(field, id).ifPresent(selected::add));
                relations.put(field.key(), new EditorialViews.Choices(results, selected));
            }
        }
        return relations;
    }

    /** A page of eligible additions of a relationship field, checked for the editor's scope before paging. */
    private EditorialViews.Results results(String area, EditorialCatalog.Field field, UUID record, String query,
                                           int offset, Set<String> added) {
        var page = catalog.choices(area, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP,
                record, field.key(), query, offset, RESULTS));
        String target = BASE + area + (record == null ? "" : "/" + record);
        String search = BASE + area + RELATIONS + "/" + field.key() + (record == null ? "" : "?record=" + record);
        return new EditorialViews.Results(field.key(), !field.repeated(), page.items().stream().map(choice ->
                new EditorialViews.Option(choice.id().toString(), choice.name(), added.contains(choice.id().toString())))
                .toList(), offset, page.nextOffset(), search, target + RELATIONS);
    }

    /** A draft selection with the name the editor may read, or nothing for unknown and inaccessible records. */
    private Optional<EditorialViews.Option> selection(EditorialCatalog.Field field, String id) {
        try {
            var target = catalog.read(field.targetArea(), UUID.fromString(id));
            return Optional.of(new EditorialViews.Option(id, target.summary().name(), true));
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

    private static List<EditorialViews.Option> areas(String current) {
        return Arrays.stream(CatalogArea.values()).map(area -> new EditorialViews.Option(BASE + area.slug(),
                area.displayName(), area.slug().equals(current))).toList();
    }

    /** A refused preview with its safe reasons, those tied to a form control also for marking the control. */
    private static EditorialViews.Preview unavailable(EditorialCatalogException failure,
                                                      List<EditorialCatalog.Field> fields) {
        return EditorialViews.Preview.unavailable(problems(failure), EditorialForms.fieldProblems(fields,
                failure.issues()));
    }

    private static List<String> problems(EditorialCatalogException failure) {
        return failure.issues().stream().map(issue -> issue.field() + ": " + issue.message()).toList();
    }

    private static HttpStatus status(EditorialCatalogException failure) {
        return EditorialApiErrors.status(failure.reason());
    }

    private static String label(String area) {
        return CatalogArea.fromPathSegment(area).map(CatalogArea::displayName)
                .orElse(area.toUpperCase(Locale.ROOT));
    }

    private static String singular(String area) {
        return CatalogArea.fromPathSegment(area).map(CatalogArea::singularName).orElse("entry");
    }
}
