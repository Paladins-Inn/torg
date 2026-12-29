/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import de.paladinsinn.torg.core.content.image.web.ImageFieldView;

import java.util.List;
import java.util.Map;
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
     * @param areas sidebar navigation to every editable category, the current one checked
     */
    public record Chrome(String title, CsrfViewModel csrf, ToastRegionViewModel toasts, String editor,
                         List<Option> areas) {
        public Chrome {
            areas = areas == null ? List.of() : List.copyOf(areas);
        }

        /** Chrome without category navigation. */
        public Chrome(String title, CsrfViewModel csrf, ToastRegionViewModel toasts, String editor) {
            this(title, csrf, toasts, editor, List.of());
        }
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
     */
    public record ListPage(Chrome chrome, String area, String areaLabel, String query, List<Hit> hits,
                           String nextPath) {
        public String createPath() {
            return "/admin/catalog/" + area + "/new";
        }
    }

    /**
     * A user-facing message without protected source.
     * @param level Bootstrap alert level
     * @param text message
     * @param details safe field diagnostics
     * @param links element id of the form control of a detail, for the link from the error summary to the control
     *              (A11Y-16); a detail without a control has none
     */
    public record Message(String level, String text, List<String> details, Map<String, String> links) {
        public Message {
            links = Map.copyOf(links);
        }

        /** A message without links to form controls. */
        public Message(String level, String text, List<String> details) {
            this(level, text, details, Map.of());
        }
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
     * @param remote option search endpoint of a reference column (ADR-034), or {@code null} for a plain input
     * @param options labels of the referenced records in the column's current cells
     */
    public record Column(String key, String label, boolean numeric, String remote, List<Option> options) {
        public Column {
            options = options == null ? List.of() : List.copyOf(options);
        }

        public Column(String key, String label, boolean numeric) {
            this(key, label, numeric, null, List.of());
        }

        /** Whether the column references other records and is rendered as a searchable select. */
        public boolean reference() {
            return remote != null;
        }

        /** Label of a referenced record in a cell, falling back to the stored value. */
        public String label(String value) {
            return options.stream().filter(option -> option.value().equals(value)).map(Option::label).findFirst()
                    .orElse(value);
        }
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
     *             {@code list}, {@code select}, {@code rows}, {@code image} (shown only) or {@code relationship}
     * @param name form parameter name; a relationship posts its selection as {@code <name>.selected}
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
     * @param multiple whether a select control accepts several values
     * @param remote option search endpoint of a select control (ADR-034), or {@code null} when all options are
     *               rendered into the page
     * @param creatable whether new values may be typed in, such as new tags (ADR-035)
     * @param required whether the field needs a value; the label shows "(required)" and the control carries
     *                 {@code required} (A11Y-16)
     */
    @lombok.Builder(toBuilder = true)
    public record Input(String kind, String name, String id, String label, String value, List<String> choices,
                        List<Row> rows, List<Column> columns, List<String> values, List<Option> options,
                        Relation relation, List<Option> markers, List<Option> links, List<String> problems,
                        boolean multiple, String remote, boolean creatable, boolean required) {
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
     * Options of a reference control (ADR-034).
     * @param options every choice of a small, preloaded set (such as assignable publications or cosms), with the
     *                value posted and the label shown; empty for a searched set
     * @param remote option search endpoint of a large set, or {@code null} when {@code options} is complete
     */
    public record Source(List<Option> options, String remote) {
        public Source {
            options = options == null ? List.of() : List.copyOf(options);
        }
    }

    /**
     * Relationship search state prepared by the controller (FR-019, ADR-034).
     * @param results eligible, permitted records of the search submitted without JavaScript, offered as further
     *                options; empty unless such a search was submitted
     * @param nextOffset offset of the next search page without JavaScript, or {@code null}
     * @param remote option search endpoint used by the enhanced select
     * @param fallbackPath form action that re-renders the page with the draft and the search without JavaScript
     */
    public record Search(List<Option> results, Integer nextOffset, String remote, String fallbackPath) {
        public Search {
            results = List.copyOf(results);
        }
    }

    /**
     * A relationship control: a select of the current members and the draft's selection.
     * @param single whether at most one record can be chosen, such as the group of a perk
     * @param query current search text of the search without JavaScript
     * @param nextOffset offset of the next search page without JavaScript, or {@code null}
     * @param fallbackPath form action of the search without JavaScript
     */
    public record Relation(boolean single, String query, Integer nextOffset, String fallbackPath) {
        public Relation {
            query = query == null ? "" : query;
        }
    }

    /**
     * One page of the options of a searched reference field (ADR-034).
     * @param options choices with the value the form posts and their label
     * @param nextOffset offset of the next page, or {@code null}
     */
    public record Options(List<Option> options, Integer nextOffset) {
        public Options {
            options = List.copyOf(options);
        }
    }

    /**
     * The preview of a draft in a separate browser window (ADR-034).
     * @param chrome page chrome
     * @param preview the rendered or refused preview
     */
    public record PreviewWindow(Chrome chrome, Preview preview) {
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
     * The page that changes the images of a record (ADR-042).
     * @param chrome page chrome
     * @param area area path segment
     * @param areaLabel area display name
     * @param id record UUID
     * @param name record name
     * @param revision revision the form is based on
     * @param images the image fields with their labels
     * @param message why the last change failed, or {@code null}
     */
    public record ImagesPage(Chrome chrome, String area, String areaLabel, UUID id, String name, long revision,
                             List<ImageInput> images, String message) {
        public ImagesPage {
            images = List.copyOf(images);
        }

        /** The edit page of the record. */
        public String recordPath() {
            return "/admin/catalog/" + area + "/" + id;
        }
    }

    /**
     * An image field of a record.
     * @param label label of the field, such as "Logo"
     * @param view view of the shared image field of torg-content
     */
    public record ImageInput(String label, ImageFieldView view) {
    }

    /**
     * The page that confirms the deletion of a record.
     * @param chrome page chrome
     * @param area area path segment
     * @param areaLabel area display name
     * @param id record UUID
     * @param name record name
     * @param revision revision the deletion is based on
     * @param message why the last attempt failed, or {@code null}
     */
    public record DeletePage(Chrome chrome, String area, String areaLabel, UUID id, String name, long revision,
                             String message) {
        /** The edit page of the record. */
        public String recordPath() {
            return "/admin/catalog/" + area + "/" + id;
        }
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

        /** Target of the preview rendered into a separate browser window (ADR-034). */
        public String previewWindowPath() {
            return previewPath() + "/window";
        }

        /** Where discarding leads: the saved record, or a fresh creation form. */
        public String discardPath() {
            return id == null ? "/admin/catalog/" + area + "/new" : path();
        }

        /** The page that changes the images of the record, or {@code null} for a category without images. */
        public String imagesPath() {
            return creating() || inputs.stream().noneMatch(input -> "image".equals(input.kind())) ? null
                    : path() + "/images";
        }

        /** The page that confirms the deletion of the record, or {@code null} where nobody can delete a record. */
        public String deletePath() {
            return !creating() && CatalogArea.fromPathSegment(area).filter(CatalogArea::isDeletable).isPresent()
                    ? path() + "/delete" : null;
        }

        /** The history of the record, or {@code null} on creation (ADR-066). */
        public String historyPath() {
            return creating() ? null : path() + "/history";
        }

        public boolean creating() {
            return id == null;
        }

        /** Whether the Preview tab is shown first, as after a native preview submission without JavaScript. */
        public boolean previewActive() {
            return preview != null;
        }

        /** Whether a save or a preview submitted without JavaScript failed, shown as a danger alert (A11Y-16). */
        public boolean failed() {
            return messages.stream().anyMatch(message -> "danger".equals(message.level()));
        }

        /** The title of the page; after a failed submission it starts with "Error: " (A11Y-16). */
        public String title() {
            return failed() ? "Error: " + chrome.title() : chrome.title();
        }
    }
}
