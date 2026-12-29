<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.EditPage page

@template.admin.layout.page(title = page.title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(),
head = @`
    <link rel="stylesheet" href="/webjars/easymde/dist/easymde.min.css">
    <link rel="stylesheet" href="/webjars/tom-select/dist/css/tom-select.bootstrap5.min.css">
`, scripts = @`
    <script src="/webjars/easymde/dist/easymde.min.js"></script>
    <script src="/torg/js/markdown-editor.js"></script>
    <script src="/webjars/tom-select/dist/js/tom-select.complete.min.js"></script>
    <%-- The shared accessible searchable select boxes of torg-content (A11Y-32), created by editorial-editor.js; the
         English texts of the script apply, like the rest of the Torg Codex UI (ADR-044). --%>
    <script src="/torg/js/searchable-selects.js" data-auto="false"></script>
    @if(page.uploadsImages())
        <%-- The shared image fields of torg-content: drag-and-drop, paste, and a preview of the chosen file; without the
             script the file inputs work alone (ADR-042). --%>
        <script src="/torg/js/image-field.js"></script>
    @endif
    <script src="/themes/admin/editorial-editor.js"></script>
`, content = @`
    <nav aria-label="breadcrumb">
        <ol class="breadcrumb">
            <li class="breadcrumb-item"><a href="/admin/catalog/${page.area()}">${page.areaLabel()}</a></li>
            <li class="breadcrumb-item active" aria-current="page">${page.name()}</li>
        </ol>
    </nav>
    <h1 class="h3 mb-3">${page.name()}</h1>
    <div id="editorial-messages">
        @for(var message : page.messages())
            @if(!"danger".equals(message.level()))
                <%-- The result of an action becomes a toast (messages.js, ADR-024). --%>
                <div class="alert alert-${message.level()}" data-torg-message="${message.level()}">${message.text()}</div>
            @else
            <%-- The summary of a failed submission takes the focus (editorial-editor.js, A11Y-16). --%>
            <div class="alert alert-danger" role="alert"
                 id="editorial-error-summary"
                 tabindex="-1">
                ${message.text()}
                @if(!message.details().isEmpty())
                    <ul class="mb-0">
                        @for(var detail : message.details())
                            @if(message.links().get(detail) != null)
                                <%-- editorial-editor.js moves the focus to the control, also into an editor or a searchable
                                     select box, and opens the Edit tab first (A11Y-16). --%>
                                <li><a class="alert-link" href="#${message.links().get(detail)}" data-error-field="${message.links().get(detail)}">${detail}</a></li>
                            @else
                                <li>${detail}</li>
                            @endif
                        @endfor
                    </ul>
                @endif
                <div class="mt-2"><a class="alert-link" href="${page.discardPath()}">${page.creating()
                        ? "Start over" : "Load the saved version"}</a>
                    (unsaved changes on this page are discarded).</div>
            </div>
            @endif
        @endfor
    </div>
    <div class="editorial-actions d-flex flex-wrap align-items-center gap-2 mb-3">
        <button id="editorial-save" class="btn btn-primary" type="submit" form="editorial-form">
            <i class="bi bi-check-lg me-1" aria-hidden="true"></i>${page.creating() ? "Create" : "Save"}
        </button>
        <%-- The preview sends the texts only, never the chosen image files: nothing is uploaded or stored. --%>
        <button id="editorial-preview-button" class="btn btn-outline-info" type="submit" form="editorial-form"
                formaction="${page.previewPath()}" formenctype="application/x-www-form-urlencoded"
                hx-post="${page.previewPath()}" hx-encoding="application/x-www-form-urlencoded" hx-include="#editorial-form"
                hx-target="#editorial-preview" hx-swap="innerHTML" hx-sync="#editorial-form:replace"
                hx-status:403="swap:innerHTML" hx-status:409="swap:innerHTML" hx-status:422="swap:innerHTML">
            <i class="bi bi-eye me-1" aria-hidden="true"></i>Preview
        </button>
        <button id="editorial-preview-window" class="btn btn-outline-info" type="submit" form="editorial-form"
                formaction="${page.previewWindowPath()}" formenctype="application/x-www-form-urlencoded"
                formtarget="editorial-preview-window" data-preview-window>
            <i class="bi bi-box-arrow-up-right me-1" aria-hidden="true"></i>Open preview in window
        </button>
        <a id="editorial-discard" class="btn btn-outline-secondary" href="${page.discardPath()}" data-editorial-discard>
            <i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>Discard changes
        </a>
        @if(page.deletePath() != null)
            <a id="editorial-delete" class="btn btn-outline-danger" href="${page.deletePath()}">
                <i class="bi bi-trash me-1" aria-hidden="true"></i>Delete
            </a>
        @endif
    </div>
    <ul class="nav nav-tabs mb-3" id="editorial-tabs" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link${page.previewActive() ? "" : " active"}" id="editorial-tab-edit" type="button"
                    role="tab" data-bs-toggle="tab" data-bs-target="#editorial-edit-pane"
                    aria-controls="editorial-edit-pane" aria-selected="${!page.previewActive()}">
                <i class="bi bi-pencil me-1" aria-hidden="true"></i>Edit
            </button>
        </li>
        <li class="nav-item" role="presentation">
            <button class="nav-link${page.previewActive() ? " active" : ""}" id="editorial-tab-preview" type="button"
                    role="tab" data-bs-toggle="tab" data-bs-target="#editorial-preview-pane"
                    aria-controls="editorial-preview-pane" aria-selected="${page.previewActive()}">
                <i class="bi bi-eye me-1" aria-hidden="true"></i>Preview
            </button>
        </li>
        @if(page.historyPath() != null)
            <li class="nav-item" role="presentation">
                <button class="nav-link" id="editorial-tab-history" type="button" role="tab" data-bs-toggle="tab"
                        data-bs-target="#editorial-history-pane" aria-controls="editorial-history-pane"
                        aria-selected="false" hx-get="${page.historyPath()}" hx-trigger="shown.bs.tab once"
                        hx-target="#editorial-history-slot" hx-swap="innerHTML">
                    <i class="bi bi-clock-history me-1" aria-hidden="true"></i>History
                </button>
            </li>
        @endif
    </ul>
    <div class="tab-content">
        <div class="tab-pane fade${page.previewActive() ? "" : " show active"}" id="editorial-edit-pane" role="tabpanel"
             aria-labelledby="editorial-tab-edit" tabindex="0">
            <%-- novalidate: the server checks the fields and names the errors at them; required marks the fields that
                 need a value (A11Y-16). --%>
            <form id="editorial-form" method="post" action="${page.path()}"
                  enctype="${page.uploadsImages() ? "multipart/form-data" : null}" data-editorial-form novalidate>
                @if(page.chrome().csrf() != null)
                    <input type="hidden" name="${page.chrome().csrf().parameterName()}" value="${page.chrome().csrf().token()}">
                @endif
                @if(page.hasImages())
                    <%-- The texts take two thirds and the images one third; below the breakpoint the images follow the
                         texts. A record without images uses the full width. --%>
                    <div class="row g-4">
                    <div class="col-12 col-lg-8">
                @endif
                @for(var input : page.inputs())
                    @if("readonly".equals(input.kind()))
                        <div class="mb-3">
                            <span class="form-label d-block">${input.label()}</span>
                            <div class="form-control-plaintext" id="${input.id()}">${input.value()}</div>
                        </div>
                    @elseif("image".equals(input.kind()))
                        <%-- The images stand in the column beside the texts, below. --%>
                    @elseif("markdown".equals(input.kind()))
                        @template.admin.fragments.markdownEditor(input = input)
                    @elseif("relationship".equals(input.kind()))
                        @template.admin.fragments.editorialRelationships(input = input)
                    @elseif("select".equals(input.kind()))
                        <div class="mb-3">
                            <label class="form-label" for="${input.id()}">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</label>
                            @if(input.multiple())
                                <input type="hidden" name="${input.name()}" value="">
                            @endif
                            @template.admin.fragments.selectControl(input = input, name = input.name(),
                                    describedBy = input.describedBy(null))
                            @if(input.options().isEmpty() && input.remote() == null)
                                <p class="form-text">No record can be chosen with your editorial permissions.</p>
                            @endif
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @elseif("enum".equals(input.kind()))
                        <div class="mb-3">
                            <label class="form-label" for="${input.id()}">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</label>
                            <select class="form-select${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                    name="${input.name()}" aria-describedby="${input.describedBy(null)}"
                                    aria-invalid="${input.invalid() ? "true" : null}" required="${input.required()}">
                                <option value="" selected="${input.value().isEmpty()}">—</option>
                                @for(var choice : input.choices())
                                    <option value="${choice}" selected="${choice.equals(input.value())}">${choice}</option>
                                @endfor
                            </select>
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @elseif("rows".equals(input.kind()))
                        <fieldset class="mb-3${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                  aria-describedby="${input.describedBy(null)}" data-rows>
                            <legend class="form-label fs-6">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</legend>
                            <input type="hidden" name="${input.name()}" value="">
                            @for(var row : input.rows())
                                <div class="row g-2 mb-2">
                                    @for(int i = 0; i < input.columns().size(); i++)
                                        !{var column = input.columns().get(i);}
                                        !{var cell = row.cells().get(i);}
                                        <div class="col">
                                            @if(column.reference())
                                                <select class="form-select" name="${input.name()}.${column.key()}"
                                                        aria-label="${column.label()}" data-tom-select
                                                        data-options-url="${column.remote()}">
                                                    <option value="">—</option>
                                                    @if(!cell.isEmpty())
                                                        <option value="${cell}" selected>${column.label(cell)}</option>
                                                    @endif
                                                </select>
                                            @else
                                                <input class="form-control" name="${input.name()}.${column.key()}"
                                                       value="${cell}" aria-label="${column.label()}"
                                                       inputmode="${column.numeric() ? "numeric" : null}">
                                            @endif
                                        </div>
                                    @endfor
                                </div>
                            @endfor
                            <div class="row g-2 mb-2">
                                @for(var column : input.columns())
                                    <div class="col">
                                        @if(column.reference())
                                            <select class="form-select" name="${input.name()}.${column.key()}"
                                                    aria-label="New ${column.label().toLowerCase()}" data-tom-select
                                                    data-options-url="${column.remote()}">
                                                <option value="">—</option>
                                            </select>
                                        @else
                                            <input class="form-control" name="${input.name()}.${column.key()}" value=""
                                                   placeholder="Add ${column.label().toLowerCase()}"
                                                   aria-label="New ${column.label().toLowerCase()}"
                                                   inputmode="${column.numeric() ? "numeric" : null}">
                                        @endif
                                    </div>
                                @endfor
                            </div>
                            @template.admin.fragments.fieldProblem(input = input)
                        </fieldset>
                    @elseif("list".equals(input.kind()))
                        <fieldset class="mb-3${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                  aria-describedby="${input.describedBy(null)}">
                            <legend class="form-label fs-6">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</legend>
                            <input type="hidden" name="${input.name()}" value="">
                            @for(var item : input.values())
                                <input class="form-control mb-2" name="${input.name()}" value="${item}" aria-label="${input.label()}">
                            @endfor
                            <input class="form-control mb-2" name="${input.name()}" value="" placeholder="Add value"
                                   aria-label="New ${input.label().toLowerCase()}">
                            @template.admin.fragments.fieldProblem(input = input)
                        </fieldset>
                    @elseif("boolean".equals(input.kind()))
                        <div class="mb-3 form-check form-switch">
                            <input type="hidden" name="${input.name()}" value="false">
                            <input class="form-check-input${input.invalid() ? " is-invalid" : ""}" type="checkbox"
                                   role="switch" id="${input.id()}" name="${input.name()}" value="true"
                                   checked="${"true".equals(input.value())}" aria-describedby="${input.describedBy(null)}"
                                   aria-invalid="${input.invalid() ? "true" : null}">
                            <label class="form-check-label" for="${input.id()}">${input.label()}</label>
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @elseif("integer".equals(input.kind()))
                        <div class="mb-3">
                            <label class="form-label" for="${input.id()}">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</label>
                            <input class="form-control${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                   name="${input.name()}" value="${input.value()}" inputmode="numeric"
                                   aria-describedby="${input.describedBy(null)}"
                                   aria-invalid="${input.invalid() ? "true" : null}" required="${input.required()}">
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @else
                        <div class="mb-3">
                            <label class="form-label" for="${input.id()}">${input.label()}@if(input.required()) <span class="codex-required" aria-hidden="true">(required)</span>@endif</label>
                            <input class="form-control${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                   name="${input.name()}" value="${input.value()}"
                                   aria-describedby="${input.describedBy(null)}"
                                   aria-invalid="${input.invalid() ? "true" : null}" required="${input.required()}">
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @endif
                @endfor
                @if(page.hasImages())
                    </div>
                    <div class="col-12 col-lg-4" id="editorial-image-column">
                        @for(var input : page.inputs())
                            @if("image".equals(input.kind()))
                                <fieldset class="mb-4" id="${input.id()}">
                                    <legend class="form-label fs-6">${input.label()}</legend>
                                    @if(page.creating())
                                        <p class="form-text">Create the entry first, then add its images.</p>
                                    @else
                                        @template.torg.images.imageField(view = input.imageView(page.name()),
                                            text = de.paladinsinn.torg.core.content.image.web.ImageFieldTexts.forLocale(java.util.Locale.UK))
                                    @endif
                                </fieldset>
                            @endif
                        @endfor
                        @if(!page.creating())
                            <p class="form-text">Every image is public for everyone who knows its address, also for readers
                                without the publication. Use PNG, JPEG, or WebP files of at most 1 MiB. The favicon must be a
                                square PNG image.</p>
                        @endif
                    </div>
                    </div>
                @endif
            </form>
        </div>
        <div class="tab-pane fade${page.previewActive() ? " show active" : ""}" id="editorial-preview-pane"
             role="tabpanel" aria-labelledby="editorial-tab-preview" tabindex="0">
            <%-- No live region (A11Y-20): editorial-editor.js announces a short message after each preview, and it
                 reports failed previews itself (A11Y-19). --%>
            <div id="editorial-preview" data-reports-failures>
                @if(page.preview() != null)
                    @template.admin.fragments.editorialPreview(preview = page.preview())
                @else
                    <p class="text-muted">Use Preview to see the unsaved draft as a simulated reader.</p>
                @endif
            </div>
        </div>
        @if(page.historyPath() != null)
            <%-- The changes of the entry (ADR-066), loaded when the tab opens. --%>
            <div class="tab-pane fade" id="editorial-history-pane" role="tabpanel" aria-labelledby="editorial-tab-history"
                 tabindex="0">
                <div id="editorial-history-slot" aria-live="polite"></div>
            </div>
        @endif
    </div>
`)
