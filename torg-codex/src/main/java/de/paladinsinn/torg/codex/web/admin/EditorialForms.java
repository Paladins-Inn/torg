package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview;
import org.springframework.util.MultiValueMap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Converts between typed editorial values and the native admin form. Only submitted controls become change
 * values, so omitted fields keep their saved state; repeated fields and rows carry a hidden marker so that an
 * emptied list is submitted as such. Submitted values of read-only fields are forwarded too, so the shared rules
 * reject them exactly as on the API. Browser line breaks are normalized to the stored form. Relationship fields are
 * submitted as explicit UUID deltas ({@code relationships.<field>.add} and {@code .remove}); the form shows the
 * members the editor may read, with remove controls only for editable ones, so hidden members are never serialized
 * and stay unchanged. The search controls ({@code .q} and {@code .offset}) and the preview's ownership switches
 * ({@value #OWNED}) are never part of a change.
 */
final class EditorialForms {
    static final String VALUES = "values.";
    static final String RELATIONSHIPS = "relationships.";
    static final String REVISION = "revision";
    static final String ADD = ".add";
    static final String QUERY = ".q";
    static final String OFFSET = ".offset";
    /** Browser-only ownership switches of the preview; never part of a change. */
    static final String OWNED = "preview.owned";
    private static final String TRUE = "true";
    private static final String REMOVE = ".remove";

    private EditorialForms() {
    }

    /** Builds the change from the submitted controls of the operation's fields. */
    static EditorialCatalog.Change change(MultiValueMap<String, String> form, List<Field> fields) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Field field : fields) {
            String name = VALUES + field.key();
            if (field.kind() == Kind.RECORD && field.repeated()) {
                if (form.containsKey(name)) {
                    values.put(field.key(), rows(form, name, field.children()));
                }
            } else if (field.kind() == Kind.RECORD) {
                Map<String, Object> record = new LinkedHashMap<>();
                field.children().stream().filter(child -> form.containsKey(name + "." + child.key()))
                        .forEach(child -> record.put(child.key(), text(form.getFirst(name + "." + child.key()))));
                if (!record.isEmpty()) {
                    values.put(field.key(), record);
                }
            } else if (form.containsKey(name)) {
                List<String> submitted = form.get(name);
                if (field.repeated()) {
                    values.put(field.key(), submitted.stream().map(EditorialForms::text).filter(Objects::nonNull).toList());
                } else if (field.kind() == Kind.BOOLEAN) {
                    values.put(field.key(), TRUE.equals(submitted.getLast()));
                } else {
                    values.put(field.key(), text(submitted.getFirst()));
                }
            }
        }
        Map<String, EditorialCatalog.RelationDelta> relationships = new LinkedHashMap<>();
        for (Field field : fields) {
            String name = RELATIONSHIPS + field.key();
            List<String> add = filled(form.get(name + ADD));
            List<String> remove = filled(form.get(name + REMOVE));
            if (field.relationship() && (!add.isEmpty() || !remove.isEmpty())) {
                relationships.put(field.key(), new EditorialCatalog.RelationDelta(ids(field, add), ids(field, remove)));
            }
        }
        return new EditorialCatalog.Change(values, relationships);
    }

    /** Submitted values without blanks, such as the "keep the current group" choice. */
    static List<String> filled(List<String> submitted) {
        return submitted == null ? List.of() : submitted.stream().filter(value -> value != null && !value.isBlank())
                .map(String::strip).toList();
    }

    private static Set<UUID> ids(Field field, List<String> submitted) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (String value : submitted) {
            try {
                ids.add(UUID.fromString(Objects.requireNonNullElse(value, "").strip()));
            } catch (IllegalArgumentException invalid) {
                throw EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(field.key(), "type",
                        "Expected record UUIDs.")));
            }
        }
        return ids;
    }

    private static List<Map<String, Object>> rows(MultiValueMap<String, String> form, String name, List<Field> columns) {
        int size = columns.stream().mapToInt(column -> form.getOrDefault(name + "." + column.key(), List.of()).size())
                .max().orElse(0);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            boolean blank = true;
            for (Field column : columns) {
                List<String> cells = form.getOrDefault(name + "." + column.key(), List.of());
                String cell = i < cells.size() ? text(cells.get(i)) : null;
                blank &= cell == null;
                row.put(column.key(), cell != null && column.kind() == Kind.INTEGER ? integer(cell) : cell);
            }
            if (!blank) {
                rows.add(row);
            }
        }
        return rows;
    }

    private static Object integer(String value) {
        try {
            return Integer.valueOf(value.strip());
        } catch (NumberFormatException invalid) {
            return value;
        }
    }

    private static String text(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.replace("\r\n", "\n").replace('\r', '\n');
        return normalized.isBlank() ? null : normalized;
    }

    /**
     * Form controls showing the saved values overlaid with the submitted draft, if any.
     *
     * @param fields field descriptors of the operation
     * @param saved saved typed values; empty on creation
     * @param draft submitted form, or {@code null}
     * @param assignable assignable publications as options (Codex ID and title)
     * @param relations search state per editable relationship field
     * @param authoring guided Codex markup offered on Markdown fields
     * @return the controls
     */
    static List<EditorialViews.Input> inputs(List<Field> fields, Map<String, Object> saved,
                                             MultiValueMap<String, String> draft, List<EditorialViews.Option> assignable,
                                             Map<String, EditorialViews.Choices> relations,
                                             EditorialViews.Authoring authoring) {
        List<EditorialViews.Input> inputs = new ArrayList<>();
        for (Field field : fields) {
            String name = VALUES + field.key();
            String id = "field-" + field.key();
            Object value = saved.get(field.key());
            var input = EditorialViews.Input.builder().name(name).id(id).label(field.label());
            if (field.relationship() && field.mutable()) {
                inputs.add(relationship(field, value, draft, relations.get(field.key())));
            } else if (!field.mutable()) {
                inputs.add(input.kind("readonly").value(display(value)).build());
            } else if (field.kind() == Kind.RECORD && field.repeated()) {
                inputs.add(input.kind("rows").columns(field.children().stream().map(column -> new EditorialViews.Column(
                                column.key(), column.label(), column.kind() == Kind.INTEGER)).toList())
                        .rows(draft != null && draft.containsKey(name) ? draftRows(draft, name, field.children())
                                : savedRows(value, field.children())).build());
            } else if (field.kind() == Kind.RECORD) {
                Map<?, ?> record = value instanceof Map<?, ?> map ? map : Map.of();
                for (Field child : field.children()) {
                    String childName = name + "." + child.key();
                    inputs.add(EditorialViews.Input.builder().kind(kind(child)).name(childName).id(id + "-" + child.key())
                            .label(field.label() + " " + child.label().toLowerCase(Locale.ROOT))
                            .value(retained(draft, childName, record.get(child.key()))).build());
                }
            } else if (field.repeated()) {
                List<String> current = draft != null && draft.containsKey(name)
                        ? draft.get(name).stream().filter(item -> item != null && !item.isBlank()).toList()
                        : value instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
                if (field.kind() == Kind.REFERENCE && "publications".equals(field.targetArea())) {
                    inputs.add(input.kind("options").options(options(assignable, current)).build());
                } else {
                    inputs.add(input.kind("list").values(current).build());
                }
            } else {
                inputs.add(input.kind(kind(field)).value(retained(draft, name, value)).choices(field.choices())
                        .markers(field.kind() == Kind.MARKDOWN ? authoring.markers() : null)
                        .links(field.kind() == Kind.MARKDOWN ? authoring.links() : null).build());
            }
        }
        return inputs;
    }

    /**
     * Current readable members with removal marks for editable ones, the server-side search page and the draft's
     * selections, retaining a submitted draft.
     */
    private static EditorialViews.Input relationship(Field field, Object value, MultiValueMap<String, String> draft,
                                                     EditorialViews.Choices choices) {
        String name = RELATIONSHIPS + field.key();
        Set<String> removed = draft == null ? Set.of() : Set.copyOf(filled(draft.get(name + REMOVE)));
        List<EditorialViews.Member> members = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> member) {
                    String memberId = String.valueOf(member.get("id"));
                    members.add(new EditorialViews.Member(memberId, String.valueOf(member.get("name")),
                            removed.contains(memberId), Boolean.TRUE.equals(member.get("editable"))));
                }
            }
        }
        var available = Objects.requireNonNull(choices, "relationship choices");
        String query = draft == null ? null : draft.getFirst(name + QUERY);
        return EditorialViews.Input.builder().kind("relationship").name(name).id("relation-" + field.key())
                .label(field.label()).relation(new EditorialViews.Relation(available.results(), members,
                        available.selected(), query)).build();
    }

    private static String kind(Field field) {
        return switch (field.kind()) {
            case MARKDOWN -> "markdown";
            case ENUM -> "enum";
            case INTEGER -> "integer";
            case BOOLEAN -> "boolean";
            default -> "text";
        };
    }

    private static List<EditorialViews.Option> options(List<EditorialViews.Option> assignable, List<String> current) {
        Set<String> selected = new LinkedHashSet<>(current);
        List<EditorialViews.Option> options = new ArrayList<>();
        for (var option : assignable) {
            options.add(new EditorialViews.Option(option.value(), option.label(), selected.remove(option.value())));
        }
        selected.forEach(kept -> options.add(new EditorialViews.Option(kept, kept, true)));
        return options;
    }

    private static String retained(MultiValueMap<String, String> draft, String name, Object saved) {
        if (draft != null && draft.containsKey(name)) {
            // Checkboxes submit a hidden fallback before the checked value; the last value wins.
            List<String> submitted = draft.get(name);
            return submitted.isEmpty() ? "" : Objects.requireNonNullElse(submitted.getLast(), "").replace("\r\n", "\n");
        }
        return saved == null ? "" : String.valueOf(saved);
    }

    private static String display(Object value) {
        if (value instanceof List<?> list) {
            return String.join(", ", list.stream().map(String::valueOf).toList());
        }
        return value == null ? "" : String.valueOf(value);
    }

    private static List<EditorialViews.Row> savedRows(Object value, List<Field> columns) {
        List<EditorialViews.Row> rows = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> row) {
                    rows.add(new EditorialViews.Row(columns.stream()
                            .map(column -> row.get(column.key()) == null ? "" : String.valueOf(row.get(column.key())))
                            .toList()));
                }
            }
        }
        return rows;
    }

    private static List<EditorialViews.Row> draftRows(MultiValueMap<String, String> draft, String name,
                                                      List<Field> columns) {
        int size = columns.stream().mapToInt(column -> draft.getOrDefault(name + "." + column.key(), List.of()).size())
                .max().orElse(0);
        List<EditorialViews.Row> rows = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            List<String> cells = new ArrayList<>();
            for (Field column : columns) {
                List<String> submitted = draft.getOrDefault(name + "." + column.key(), List.of());
                cells.add(i < submitted.size() ? Objects.requireNonNullElse(submitted.get(i), "") : "");
            }
            if (cells.stream().anyMatch(cell -> !cell.isBlank())) {
                rows.add(new EditorialViews.Row(cells));
            }
        }
        return rows;
    }

    /** The submitted ownership switches of the preview, which only the preview reads. */
    static Set<String> owned(MultiValueMap<String, String> form) {
        return new LinkedHashSet<>(filled(form.get(OWNED)));
    }

    /** Converts a rendering of the use case into its view, keeping sanitized HTML and plain text apart. */
    static EditorialViews.Preview preview(EditorialPreview.Rendering rendering) {
        return new EditorialViews.Preview(rendering.visibility().name(), rendering.simulatedProducts(),
                rendering.ownerships().stream().map(ownership -> new EditorialViews.Option(ownership.codexId(),
                        ownership.name() + " (" + ownership.codexId() + ")", ownership.owned())).toList(),
                rendering.sections().stream().map(section -> new EditorialViews.Section(section.label(), section.html(),
                        section.text())).toList(), List.of(), List.of());
    }

    /**
     * Name and element id of an editable form control that a diagnostic can point at.
     * @param name form parameter name
     * @param id element id
     */
    record Control(String name, String id) {
    }

    /** The editable controls of the fields, named and identified exactly as {@link #inputs} renders them. */
    static List<Control> controls(List<Field> fields) {
        List<Control> controls = new ArrayList<>();
        for (Field field : fields) {
            if (!field.mutable()) {
                continue;
            }
            if (field.relationship()) {
                controls.add(new Control(RELATIONSHIPS + field.key(), "relation-" + field.key()));
            } else if (field.kind() == Kind.RECORD && !field.repeated()) {
                field.children().forEach(child -> controls.add(new Control(VALUES + field.key() + "." + child.key(),
                        "field-" + field.key() + "-" + child.key())));
            } else {
                controls.add(new Control(VALUES + field.key(), "field-" + field.key()));
            }
        }
        return controls;
    }

    /**
     * Diagnostics per element id of the control they are tied to (FR-021). A field path names its control, a nested
     * path such as a record child falls back to its field, and a field with several controls is marked on its first
     * one. Diagnostics without a matching editable control, such as stale revisions or rejected store values, are
     * left to the summary.
     */
    static Map<String, List<String>> problems(List<Control> controls, List<EditorialCatalog.Issue> issues) {
        Map<String, List<String>> problems = new LinkedHashMap<>();
        for (var issue : issues) {
            target(controls, issue.field()).ifPresent(id -> problems.computeIfAbsent(id, key -> new ArrayList<>())
                    .add(issue.message()));
        }
        return problems;
    }

    private static Optional<String> target(List<Control> controls, String field) {
        if (field == null || field.isBlank()) {
            return Optional.empty();
        }
        var exact = controls.stream().filter(control -> control.name().equals(VALUES + field)
                || control.name().equals(RELATIONSHIPS + field)).findFirst();
        if (exact.isPresent()) {
            return exact.map(Control::id);
        }
        var nested = controls.stream().filter(control -> control.name().startsWith(VALUES + field + ".")).findFirst();
        if (nested.isPresent()) {
            return nested.map(Control::id);
        }
        int dot = field.indexOf('.');
        return dot > 0 ? target(controls, field.substring(0, dot)) : Optional.empty();
    }

    /** The diagnostics of a refused htmx preview that are tied to a control of the fields. */
    static List<EditorialViews.FieldProblem> fieldProblems(List<Field> fields, List<EditorialCatalog.Issue> issues) {
        List<EditorialViews.FieldProblem> problems = new ArrayList<>();
        problems(controls(fields), issues).forEach((id, messages) -> messages.forEach(message ->
                problems.add(new EditorialViews.FieldProblem(id, message))));
        return problems;
    }

    /** The page with every editable control that a diagnostic is tied to marked invalid; the summary is kept. */
    static EditorialViews.EditPage mark(EditorialViews.EditPage page, List<EditorialCatalog.Issue> issues) {
        if (issues.isEmpty()) {
            return page;
        }
        var problems = problems(page.inputs().stream().filter(input -> !"readonly".equals(input.kind()))
                .map(input -> new Control(input.name(), input.id())).toList(), issues);
        var inputs = page.inputs().stream().map(input -> problems.containsKey(input.id())
                ? input.toBuilder().problems(problems.get(input.id())).build() : input).toList();
        return new EditorialViews.EditPage(page.chrome(), page.area(), page.areaLabel(), page.id(), page.name(),
                page.revision(), inputs, page.messages(), page.saved(), page.preview());
    }
}
