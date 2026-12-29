/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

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
 * reject them exactly as on the API. Browser line breaks are normalized to the stored form. References to other
 * records are selects (ADR-034) that post the same slugs, Codex IDs or UUIDs as before. A relationship posts its
 * complete selection ({@code relationships.<field>.selected} with the marker {@code .present}); it becomes the
 * explicit UUID delta of the shared rules: selected records that are no current member are added, and current
 * members that are no longer selected are removed. Hidden members are never serialized, so they stay unchanged. The
 * explicit deltas ({@code .add} and {@code .remove}) are still
 * accepted. The search controls ({@code .q} and {@code .offset}) and the preview's ownership switches
 * ({@value #OWNED_FIELD}) are never part of a change. The images of an entry are part of the form of its edit page,
 * but not of the change of its texts; {@link EditorialImageUploads} reads them.
 */
final class EditorialForms {
    static final String VALUES = "values.";
    static final String RELATIONSHIPS = "relationships.";
    static final String ADD = ".add";
    static final String SELECTED = ".selected";
    static final String PRESENT = ".present";
    static final String QUERY = ".q";
    static final String OFFSET = ".offset";
    /** Browser-only ownership switches of the preview; never part of a change. */
    static final String OWNED_FIELD = "preview.owned";
    /** Target area of tag references, whose select accepts new tag names (ADR-035). */
    static final String TAGS = "tags";
    private static final String TRUE = "true";
    private static final String REMOVE = ".remove";

    private EditorialForms() {
    }

    /** Builds the change from the submitted controls of the operation's fields of a creation. */
    static EditorialCatalog.Change change(MultiValueMap<String, String> form, List<Field> fields) {
        return change(form, fields, Map.of());
    }

    /**
     * Builds the change from the submitted controls of the operation's fields.
     *
     * @param form submitted form
     * @param fields field descriptors of the operation
     * @param saved the stored values, whose relationship members a submitted selection is compared with; empty on
     *              creation
     * @return the change
     */
    static EditorialCatalog.Change change(MultiValueMap<String, String> form, List<Field> fields,
                                          Map<String, Object> saved) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Field field : fields) {
            String name = VALUES + field.key();
            if (field.kind() == Kind.IMAGE) {
                continue;
            }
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
            if (!field.relationship()) {
                continue;
            }
            String name = RELATIONSHIPS + field.key();
            List<String> add = new ArrayList<>(filled(form.get(name + ADD)));
            List<String> remove = new ArrayList<>(filled(form.get(name + REMOVE)));
            if (form.containsKey(name + PRESENT)) {
                Set<String> selected = new LinkedHashSet<>(filled(form.get(name + SELECTED)));
                List<Member> members = members(saved.get(field.key()));
                Set<String> listed = new LinkedHashSet<>();
                members.forEach(member -> listed.add(member.id()));
                selected.stream().filter(id -> !listed.contains(id)).forEach(add::add);
                if (field.repeated()) {
                    members.stream().filter(member -> !selected.contains(member.id()))
                            .forEach(member -> remove.add(member.id()));
                }
            }
            if (!add.isEmpty() || !remove.isEmpty()) {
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

    /** Readable label of a referenced record, or nothing when the editor may not read it. */
    @FunctionalInterface
    interface Labels {
        Optional<String> label(String targetArea, String value);
    }

    /**
     * A current relationship member as listed in the stored values.
     * @param id member UUID
     * @param label member name
     */
    record Member(String id, String label) {
    }

    /**
     * Form controls showing the saved values overlaid with the submitted draft, if any.
     *
     * @param fields field descriptors of the operation
     * @param saved saved typed values; empty on creation
     * @param draft submitted form, or {@code null}
     * @param sources options of every editable reference field: preloaded or searched (ADR-034)
     * @param searches search state per editable relationship field
     * @param labels names of referenced records the editor may read, for selected values outside the options
     * @param authoring guided Codex markup offered on Markdown fields
     * @return the controls
     */
    static List<EditorialViews.Input> inputs(List<Field> fields, Map<String, Object> saved,
                                             MultiValueMap<String, String> draft,
                                             Map<String, EditorialViews.Source> sources,
                                             Map<String, EditorialViews.Search> searches, Labels labels,
                                             EditorialViews.Authoring authoring) {
        List<EditorialViews.Input> inputs = new ArrayList<>();
        for (Field field : fields) {
            String name = VALUES + field.key();
            String id = "field-" + field.key();
            Object value = saved.get(field.key());
            var input = EditorialViews.Input.builder().name(name).id(id).label(field.label()).required(field.required());
            if (field.relationship() && field.mutable()) {
                inputs.add(relationship(field, value, draft, Objects.requireNonNull(searches.get(field.key()),
                        "relationship search"), labels));
            } else if (!field.mutable()) {
                inputs.add(input.kind("readonly").value(display(value)).build());
            } else if (field.kind() == Kind.RECORD && field.repeated()) {
                List<EditorialViews.Row> rows = draft != null && draft.containsKey(name)
                        ? draftRows(draft, name, field.children()) : savedRows(value, field.children());
                inputs.add(input.kind("rows").columns(columns(field, rows, sources.get(field.key()), labels))
                        .rows(rows).build());
            } else if (field.kind() == Kind.RECORD) {
                Map<?, ?> record = value instanceof Map<?, ?> map ? map : Map.of();
                for (Field child : field.children()) {
                    String childName = name + "." + child.key();
                    inputs.add(EditorialViews.Input.builder().kind(kind(child)).name(childName).id(id + "-" + child.key())
                            .label(field.label() + " " + child.label().toLowerCase(Locale.ROOT)).required(child.required())
                            .value(retained(draft, childName, record.get(child.key()))).build());
                }
            } else if (field.kind() == Kind.REFERENCE) {
                List<String> current = field.repeated() ? repeated(draft, name, value)
                        : single(retained(draft, name, value instanceof Map<?, ?> map ? map.get("id") : value));
                inputs.add(select(field, input, current, value, sources.get(field.key()), labels));
            } else if (field.kind() == Kind.IMAGE) {
                // The image field of the edit page uploads, replaces, and removes the image in the same save (ADR-042).
                inputs.add(input.kind("image").value(display(value))
                        .image(EditorialImageUploads.view(field, display(value))).build());
            } else if (field.repeated()) {
                inputs.add(input.kind("list").values(repeated(draft, name, value)).build());
            } else {
                inputs.add(input.kind(kind(field)).value(retained(draft, name, value)).choices(field.choices())
                        .markers(field.kind() == Kind.MARKDOWN ? authoring.markers() : null)
                        .links(field.kind() == Kind.MARKDOWN ? authoring.links() : null).build());
            }
        }
        return inputs;
    }

    /** The submitted values of a repeated field without blanks, or its saved values. */
    private static List<String> repeated(MultiValueMap<String, String> draft, String name, Object value) {
        if (draft != null && draft.containsKey(name)) {
            return draft.get(name).stream().filter(item -> item != null && !item.isBlank()).toList();
        }
        return value instanceof List<?> list ? list.stream().map(EditorialForms::key).toList() : List.of();
    }

    private static List<String> single(String value) {
        return value.isBlank() ? List.of() : List.of(value);
    }

    /** The submitted value of a stored reference: a plain key, or the {@code id} of a labelled reference. */
    private static String key(Object item) {
        return item instanceof Map<?, ?> map ? String.valueOf(map.get("id")) : String.valueOf(item);
    }

    /**
     * A select of a reference field: the preloaded options, then selected values outside them with the name the
     * editor may read, or the stored key itself.
     */
    private static EditorialViews.Input select(Field field, EditorialViews.Input.InputBuilder input, List<String> current,
                                               Object stored, EditorialViews.Source source, Labels labels) {
        Map<String, String> known = new LinkedHashMap<>();
        if (stored instanceof List<?> list) {
            list.stream().filter(Map.class::isInstance).map(Map.class::cast)
                    .forEach(map -> known.put(String.valueOf(map.get("id")), String.valueOf(map.get("name"))));
        } else if (stored instanceof Map<?, ?> map) {
            known.put(String.valueOf(map.get("id")), String.valueOf(map.get("name")));
        }
        var available = source == null ? new EditorialViews.Source(List.of(), null) : source;
        Set<String> selected = new LinkedHashSet<>(current);
        List<EditorialViews.Option> options = new ArrayList<>();
        for (var option : available.options()) {
            options.add(new EditorialViews.Option(option.value(), option.label(), selected.remove(option.value())));
        }
        for (String kept : selected) {
            String label = known.containsKey(kept) ? known.get(kept)
                    : labels.label(field.targetArea(), kept).orElse(kept);
            options.add(new EditorialViews.Option(kept, label, true));
        }
        return input.kind("select").multiple(field.repeated()).options(options).remote(available.remote())
                .creatable(field.repeated() && TAGS.equals(field.targetArea())).build();
    }

    /** Columns of repeated rows; a reference column is a searched select labelled by the records it names. */
    private static List<EditorialViews.Column> columns(Field field, List<EditorialViews.Row> rows,
                                                       EditorialViews.Source source, Labels labels) {
        List<EditorialViews.Column> columns = new ArrayList<>();
        for (int i = 0; i < field.children().size(); i++) {
            Field column = field.children().get(i);
            if (column.kind() != Kind.REFERENCE) {
                columns.add(new EditorialViews.Column(column.key(), column.label(), column.kind() == Kind.INTEGER));
                continue;
            }
            int index = i;
            List<EditorialViews.Option> named = rows.stream().map(row -> row.cells().get(index))
                    .filter(cell -> !cell.isBlank()).distinct()
                    .map(cell -> new EditorialViews.Option(cell, labels.label(column.targetArea(), cell).orElse(cell),
                            true)).toList();
            columns.add(new EditorialViews.Column(column.key(), column.label(), false,
                    source == null ? null : source.remote(), named));
        }
        return columns;
    }

    /**
     * A relationship select: the current members, selected unless the draft deselects them, the draft's
     * further selections the editor may still read and the results of a search submitted without JavaScript.
     */
    private static EditorialViews.Input relationship(Field field, Object value, MultiValueMap<String, String> draft,
                                                     EditorialViews.Search search, Labels labels) {
        String name = RELATIONSHIPS + field.key();
        List<Member> members = members(value);
        Set<String> selected = new LinkedHashSet<>();
        if (draft != null && draft.containsKey(name + PRESENT)) {
            selected.addAll(filled(draft.get(name + SELECTED)));
        } else {
            members.forEach(member -> selected.add(member.id()));
            if (draft != null) {
                filled(draft.get(name + REMOVE)).forEach(selected::remove);
                selected.addAll(filled(draft.get(name + ADD)));
            }
        }
        List<EditorialViews.Option> options = new ArrayList<>();
        Set<String> offered = new LinkedHashSet<>();
        for (Member member : members) {
            options.add(new EditorialViews.Option(member.id(), member.label(), selected.contains(member.id())));
            offered.add(member.id());
        }
        for (String id : selected) {
            if (offered.add(id)) {
                labels.label(field.targetArea(), id).ifPresent(label -> options.add(new EditorialViews.Option(id, label,
                        true)));
            }
        }
        search.results().stream().filter(result -> offered.add(result.value()))
                .forEach(result -> options.add(new EditorialViews.Option(result.value(), result.label(), false)));
        String query = draft == null ? null : draft.getFirst(name + QUERY);
        return EditorialViews.Input.builder().kind("relationship").name(name).id("relation-" + field.key())
                .label(field.label()).required(field.required()).multiple(field.repeated()).options(options)
                .remote(search.remote())
                .relation(new EditorialViews.Relation(!field.repeated(), query, search.nextOffset(),
                        search.fallbackPath())).build();
    }

    /** The current members listed in a relationship's stored value; the deprecated {@code editable} is ignored. */
    static List<Member> members(Object value) {
        List<Member> members = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> member) {
                    members.add(new Member(String.valueOf(member.get("id")), String.valueOf(member.get("name"))));
                }
            }
        }
        return members;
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
        return new LinkedHashSet<>(filled(form.get(OWNED_FIELD)));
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
            if (!field.mutable() || field.kind() == Kind.IMAGE) {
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

    /** A diagnostic as an entry of the error summary. */
    static String detail(EditorialCatalog.Issue issue) {
        return issue.field() + ": " + issue.message();
    }

    /**
     * The page with every editable control that a diagnostic is tied to marked invalid; the entries of the summary link
     * to these controls (A11Y-16).
     */
    static EditorialViews.EditPage mark(EditorialViews.EditPage page, List<EditorialCatalog.Issue> issues) {
        if (issues.isEmpty()) {
            return page;
        }
        var controls = page.inputs().stream().filter(input -> !"readonly".equals(input.kind()))
                .map(input -> new Control(input.name(), input.id())).toList();
        var problems = problems(controls, issues);
        Map<String, String> links = new LinkedHashMap<>();
        issues.forEach(issue -> target(controls, issue.field()).ifPresent(id -> links.putIfAbsent(detail(issue), id)));
        var messages = page.messages().stream().map(message -> new EditorialViews.Message(message.level(),
                message.text(), message.details(), links)).toList();
        var inputs = page.inputs().stream().map(input -> problems.containsKey(input.id())
                ? input.toBuilder().problems(problems.get(input.id())).build() : input).toList();
        return new EditorialViews.EditPage(page.chrome(), page.area(), page.areaLabel(), page.id(), page.name(),
                inputs, messages, page.saved(), page.preview());
    }
}
