package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;

import java.util.List;
import java.util.UUID;

/** Presentation models of the editorial admin pages; they carry no reader DTOs or rendered reader output. */
public final class EditorialViews {
    private EditorialViews() {
    }

    /**
     * Shared page chrome.
     * @param title page title
     * @param csrf anti-forgery token metadata
     * @param toasts admin toast region
     * @param editor display name of the signed-in editor, or {@code null} when unknown
     */
    public record Chrome(String title, CsrfViewModel csrf, ToastRegionViewModel toasts, String editor) {
    }

    /**
     * A search hit.
     * @param id record UUID
     * @param name display name
     * @param path edit page path
     */
    public record Hit(UUID id, String name, String path) {
    }

    /**
     * Catalog search page.
     * @param chrome page chrome
     * @param area area path segment
     * @param areaLabel area display name
     * @param query current search text
     * @param hits authorized hits
     * @param nextPath path of the next page, or {@code null}
     * @param areas navigation to every editable category
     */
    public record ListPage(Chrome chrome, String area, String areaLabel, String query, List<Hit> hits, String nextPath,
                           List<Option> areas) {
        public String createPath() {
            return "/admin/catalog/" + area + "/new";
        }
    }

    /**
     * A user-facing message without protected source.
     * @param level Bootstrap alert level
     * @param text message
     * @param details safe field diagnostics
     */
    public record Message(String level, String text, List<String> details) {
    }

    /**
     * A repeated row of a record field such as a required skill, one cell per column.
     * @param cells cell values in column order
     */
    public record Row(List<String> cells) {
    }

    /**
     * A column of repeated rows.
     * @param key nested value key, used in the form parameter name
     * @param label label
     * @param numeric whether the column holds whole numbers
     */
    public record Column(String key, String label, boolean numeric) {
    }

    /**
     * A selectable option, such as an assignable publication or a category.
     * @param value submitted value or link target
     * @param label label
     * @param checked whether selected
     */
    public record Option(String value, String label, boolean checked) {
    }

    /**
     * One form control.
     * @param kind {@code readonly}, {@code text}, {@code integer}, {@code boolean}, {@code enum}, {@code markdown},
     *             {@code list}, {@code options}, {@code rows} or {@code relationship}
     * @param name form parameter name; relationship deltas use {@code <name>.add} and {@code <name>.remove}
     * @param id element id
     * @param label label
     * @param value current or retained value; a help note for relationships
     * @param choices enum choices
     * @param rows repeated rows
     * @param columns columns of repeated rows
     * @param values repeated values of a list
     * @param options selectable options such as assignable publications
     * @param relation the members, search and selections of a relationship
     * @param markers publications a Markdown field may name in a DRM condition (Codex ID and label)
     * @param links categories of Codex link targets of a Markdown field (path segment and label)
     * @param problems safe diagnostics of a rejected save, preview or search tied to this control (FR-021)
     */
    @lombok.Builder(toBuilder = true)
    public record Input(String kind, String name, String id, String label, String value, List<String> choices,
                        List<Row> rows, List<Column> columns, List<String> values, List<Option> options,
                        Relation relation, List<Option> markers, List<Option> links, List<String> problems) {
        public Input {
            value = value == null ? "" : value;
            choices = choices == null ? List.of() : List.copyOf(choices);
            rows = rows == null ? List.of() : List.copyOf(rows);
            columns = columns == null ? List.of() : List.copyOf(columns);
            values = values == null ? List.of() : List.copyOf(values);
            options = options == null ? List.of() : List.copyOf(options);
            markers = markers == null ? List.of() : List.copyOf(markers);
            links = links == null ? List.of() : List.copyOf(links);
            problems = problems == null ? List.of() : List.copyOf(problems);
        }

        /** Whether the control is marked invalid. */
        public boolean invalid() {
            return !problems.isEmpty();
        }

        /** Element id of the message below the control. */
        public String problemId() {
            return id + "-problem";
        }

        /**
         * The {@code aria-describedby} value: the message below the control, if any, followed by other descriptions.
         * @param others ids of further descriptions such as a help text, or {@code null}
         * @return the ids, or {@code null} when there is nothing to reference
         */
        public String describedBy(String others) {
            if (!invalid()) {
                return others;
            }
            return others == null ? problemId() : problemId() + " " + others;
        }
    }

    /**
     * A diagnostic tied to a form control, sent with an htmx preview fragment so the browser can show it below the
     * control (FR-021).
     * @param input element id of the control
     * @param message safe diagnostic
     */
    public record FieldProblem(String input, String message) {
    }

    /**
     * Guided Codex markup of Markdown fields.
     * @param markers publications the editor may name in a DRM condition (Codex ID and label)
     * @param links categories of Codex link targets (path segment and label)
     */
    public record Authoring(List<Option> markers, List<Option> links) {
        public static final Authoring NONE = new Authoring(List.of(), List.of());

        public Authoring {
            markers = List.copyOf(markers);
            links = List.copyOf(links);
        }
    }

    /**
     * One page of Codex link targets the editor may read, for guided link insertion.
     * @param options targets with the complete Codex reference as value
     * @param more whether more targets match the search
     */
    public record Links(List<Option> options, boolean more) {
        public Links {
            options = List.copyOf(options);
        }
    }

    /**
     * A current member of a relationship.
     * @param value member UUID
     * @param label member name
     * @param removed whether marked for removal
     * @param editable whether the editor may remove it; other readable members are shown read-only
     */
    public record Member(String value, String label, boolean removed, boolean editable) {
    }

    /**
     * One page of the server-side relationship search (FR-019), rendered into the form and as an htmx fragment.
     * @param field relationship field key
     * @param single whether at most one record can be chosen, such as the group of a perk
     * @param options eligible, permitted records of the page; checked when selected in the draft
     * @param offset offset of the page
     * @param nextOffset offset of the next page, or {@code null}
     * @param searchPath htmx search endpoint including the record parameter
     * @param fallbackPath form action that re-renders the page with the draft and the search without JavaScript
     */
    public record Results(String field, boolean single, List<Option> options, int offset, Integer nextOffset,
                          String searchPath, String fallbackPath) {
        public Results {
            options = List.copyOf(options);
        }

        /** Base name of the relationship's form parameters. */
        public String name() {
            return "relationships." + field;
        }

        /** Base element id of the relationship's controls. */
        public String id() {
            return "relation-" + field;
        }
    }

    /**
     * Search state of a relationship field prepared by the controller.
     * @param results the current search page
     * @param selected records added in the submitted draft that are not on the page, with their names
     */
    public record Choices(Results results, List<Option> selected) {
        public Choices {
            selected = List.copyOf(selected);
        }
    }

    /**
     * A relationship control.
     * @param results the current search page
     * @param members current members the editor may read
     * @param selected records added in the submitted draft that are not on the page
     * @param query current search text
     */
    public record Relation(Results results, List<Member> members, List<Option> selected, String query) {
        public Relation {
            members = List.copyOf(members);
            selected = List.copyOf(selected);
            query = query == null ? "" : query;
        }
    }

    /**
     * Rendered simulated-reader preview.
     * @param visibility {@code READABLE}, {@code TEASER}, {@code HIDDEN} or {@code UNAVAILABLE}
     * @param products simulated reader products
     * @param ownerships ownership switches of the draft's publications: Codex ID, label and whether owned
     * @param sections rendered sections
     * @param problems reasons why no preview could be rendered
     * @param fields the reasons tied to form controls, for marking them below the control
     */
    public record Preview(String visibility, List<String> products, List<Option> ownerships, List<Section> sections,
                          List<String> problems, List<FieldProblem> fields) {
        public Preview {
            products = List.copyOf(products);
            ownerships = List.copyOf(ownerships);
            sections = List.copyOf(sections);
            problems = List.copyOf(problems);
            fields = List.copyOf(fields);
        }

        /** A preview that could not be rendered, with safe reasons and those tied to form controls. */
        public static Preview unavailable(List<String> problems, List<FieldProblem> fields) {
            return new Preview("UNAVAILABLE", List.of(), List.of(), List.of(), problems, fields);
        }
    }

    /**
     * Preview section.
     * @param label label
     * @param html sanitized server-rendered HTML, or {@code null}
     * @param text plain value, or {@code null}
     */
    public record Section(String label, String html, String text) {
    }

    /**
     * The edit page of a record, or the creation page when {@code id} is {@code null}.
     * @param chrome page chrome
     * @param area area path segment
     * @param areaLabel area display name
     * @param id record UUID, or {@code null} on creation
     * @param name record name, or the new-entry title
     * @param revision revision the form is based on, or {@code null} on creation
     * @param inputs form controls
     * @param messages alerts
     * @param saved whether the last save succeeded
     * @param preview preview to show, or {@code null}
     */
    public record EditPage(Chrome chrome, String area, String areaLabel, UUID id, String name, String revision,
                           List<Input> inputs, List<Message> messages, boolean saved, Preview preview) {
        /** Form target: the record, or the category on creation. */
        public String path() {
            return id == null ? "/admin/catalog/" + area : "/admin/catalog/" + area + "/" + id;
        }

        /** Target of the native and htmx preview. */
        public String previewPath() {
            return path() + "/preview";
        }

        /** Where discarding leads: the saved record, or a fresh creation form. */
        public String discardPath() {
            return id == null ? "/admin/catalog/" + area + "/new" : path();
        }

        public boolean creating() {
            return id == null;
        }
    }

    /**
     * An editor row of the display-name page.
     * @param id local editor UUID
     * @param displayName stored display name
     * @param self whether this is the signed-in editor
     * @param value value of the input: the rejected proposal after a failure, otherwise the stored name
     * @param problem field diagnostic of a rejected proposal, or {@code null}
     */
    public record EditorRow(UUID id, String displayName, boolean self, String value, String problem) {
    }

    /**
     * The display-name page: the signed-in editor first, then the other editors the chief editor may rename.
     * @param chrome shared chrome
     * @param self the signed-in editor
     * @param others other editors, empty unless the caller is the chief editor
     * @param message outcome message, or {@code null}
     */
    public record EditorsPage(Chrome chrome, EditorRow self, List<EditorRow> others, Message message) {
        public EditorsPage {
            others = List.copyOf(others);
        }
    }
}
