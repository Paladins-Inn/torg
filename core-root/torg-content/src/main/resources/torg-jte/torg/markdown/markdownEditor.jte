<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The shared Markdown editor of a form (ADR-026, ADR-054): a labelled text area with the Markdown source, its hint,
     and its error. The page loads EasyMDE and /torg/js/markdown-editor.js and calls torgMarkdownEditor.create() for the
     text areas with the attribute data-torg-markdown-editor; the hint on the keys then becomes visible.

     view   the view of the editor (MarkdownEditorView).
     text   the UI texts by key, for example MarkdownEditorTexts.forLocale(locale). --%>
@param de.paladinsinn.torg.core.content.markdown.MarkdownEditorView view
@param java.util.function.Function<String, String> text

!{var id = view.id();}
<div class="torg-markdown-editor mb-3${view.error() != null ? " torg-markdown-editor-invalid" : ""}">
    <label class="form-label" for="${id}" id="${id}-label">${view.label()}@if(view.note() != null) <span class="torg-field-note">${view.note()}</span>@endif</label>
    <div class="form-text mt-0 mb-1" id="${id}-keys" hidden>${text.apply("markdown.editor.keys")}</div>
    <textarea class="form-control font-monospace${view.error() != null ? " is-invalid" : ""}" id="${id}" name="${view.name()}"
              rows="${view.rows()}" lang="${view.language()}" data-torg-markdown-editor
              data-text-toolbar="${text.apply("markdown.editor.toolbar")}"
              data-text-heading="${text.apply("markdown.editor.heading")}"
              data-text-bold="${text.apply("markdown.editor.bold")}"
              data-text-italic="${text.apply("markdown.editor.italic")}"
              data-text-unordered-list="${text.apply("markdown.editor.unordered-list")}"
              data-text-ordered-list="${text.apply("markdown.editor.ordered-list")}"
              data-text-link="${text.apply("markdown.editor.link")}"
              aria-describedby="${view.describedBy()}" aria-invalid="${view.error() != null ? "true" : null}">
${view.value()}</textarea>
    @if(view.error() != null)
        <div class="invalid-feedback d-block" id="${id}-error">${view.error()}</div>
    @endif
    @if(view.hint() != null)
        <div class="form-text" id="${id}-help">${view.hint()}</div>
    @endif
</div>
