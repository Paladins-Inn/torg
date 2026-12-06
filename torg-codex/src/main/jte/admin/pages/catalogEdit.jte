@param de.paladinsinn.torg.codex.web.admin.EditorialViews.EditPage page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(),
head = @`
    <link rel="stylesheet" href="/webjars/easymde/dist/easymde.min.css">
`, scripts = @`
    <script src="/webjars/easymde/dist/easymde.min.js"></script>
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
            <div class="alert alert-${message.level()}" role="${"danger".equals(message.level()) ? "alert" : "status"}"
                 id="${page.saved() ? "editorial-saved" : null}">
                ${message.text()}
                @if(!message.details().isEmpty())
                    <ul class="mb-0">
                        @for(var detail : message.details())
                            <li>${detail}</li>
                        @endfor
                    </ul>
                @endif
                @if("danger".equals(message.level()))
                    <div class="mt-2"><a class="alert-link" href="${page.discardPath()}">${page.creating()
                            ? "Start over" : "Load the saved version"}</a>
                        (unsaved changes on this page are discarded).</div>
                @endif
            </div>
        @endfor
    </div>
    <div class="row g-4">
        <div class="col-xl-7">
            <form id="editorial-form" method="post" action="${page.path()}" data-editorial-form>
                @if(page.chrome().csrf() != null)
                    <input type="hidden" name="${page.chrome().csrf().parameterName()}" value="${page.chrome().csrf().token()}">
                @endif
                @if(!page.creating())
                    <input type="hidden" name="revision" value="${page.revision()}">
                @endif
                @for(var input : page.inputs())
                    @if("readonly".equals(input.kind()))
                        <div class="mb-3">
                            <span class="form-label d-block">${input.label()}</span>
                            <div class="form-control-plaintext" id="${input.id()}">${input.value()}</div>
                        </div>
                    @elseif("markdown".equals(input.kind()))
                        @template.admin.fragments.markdownEditor(input = input)
                    @elseif("relationship".equals(input.kind()))
                        @template.admin.fragments.editorialRelationships(input = input)
                    @elseif("enum".equals(input.kind()))
                        <div class="mb-3">
                            <label class="form-label" for="${input.id()}">${input.label()}</label>
                            <select class="form-select${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                    name="${input.name()}" aria-describedby="${input.describedBy(null)}">
                                <option value="" selected="${input.value().isEmpty()}">—</option>
                                @for(var choice : input.choices())
                                    <option value="${choice}" selected="${choice.equals(input.value())}">${choice}</option>
                                @endfor
                            </select>
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @elseif("rows".equals(input.kind()))
                        <fieldset class="mb-3${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                  aria-describedby="${input.describedBy(null)}">
                            <legend class="form-label fs-6">${input.label()}</legend>
                            <input type="hidden" name="${input.name()}" value="">
                            @for(var row : input.rows())
                                <div class="row g-2 mb-2">
                                    @for(int i = 0; i < input.columns().size(); i++)
                                        <div class="col"><input class="form-control" name="${input.name()}.${input.columns().get(i).key()}"
                                                                value="${row.cells().get(i)}" aria-label="${input.columns().get(i).label()}"
                                                                inputmode="${input.columns().get(i).numeric() ? "numeric" : null}"></div>
                                    @endfor
                                </div>
                            @endfor
                            <div class="row g-2 mb-2">
                                @for(var column : input.columns())
                                    <div class="col"><input class="form-control" name="${input.name()}.${column.key()}" value=""
                                                            placeholder="Add ${column.label().toLowerCase()}" aria-label="New ${column.label().toLowerCase()}"
                                                            inputmode="${column.numeric() ? "numeric" : null}"></div>
                                @endfor
                            </div>
                            @template.admin.fragments.fieldProblem(input = input)
                        </fieldset>
                    @elseif("list".equals(input.kind()))
                        <fieldset class="mb-3${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                  aria-describedby="${input.describedBy(null)}">
                            <legend class="form-label fs-6">${input.label()}</legend>
                            <input type="hidden" name="${input.name()}" value="">
                            @for(var item : input.values())
                                <input class="form-control mb-2" name="${input.name()}" value="${item}" aria-label="${input.label()}">
                            @endfor
                            <input class="form-control mb-2" name="${input.name()}" value="" placeholder="Add value"
                                   aria-label="New ${input.label().toLowerCase()}">
                            @template.admin.fragments.fieldProblem(input = input)
                        </fieldset>
                    @elseif("options".equals(input.kind()))
                        <fieldset class="mb-3${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                  aria-describedby="${input.describedBy(null)}">
                            <legend class="form-label fs-6">${input.label()}</legend>
                            <input type="hidden" name="${input.name()}" value="">
                            @if(input.options().isEmpty())
                                <p class="form-text">No publication can be assigned with your editorial permissions.</p>
                            @endif
                            @for(var option : input.options())
                                <div class="form-check">
                                    <input class="form-check-input" type="checkbox" name="${input.name()}" value="${option.value()}"
                                           id="${input.id()}-${option.value()}" checked="${option.checked()}">
                                    <label class="form-check-label" for="${input.id()}-${option.value()}">${option.label()}</label>
                                </div>
                            @endfor
                            @template.admin.fragments.fieldProblem(input = input)
                        </fieldset>
                    @elseif("boolean".equals(input.kind()))
                        <div class="mb-3 form-check">
                            <input type="hidden" name="${input.name()}" value="false">
                            <input class="form-check-input${input.invalid() ? " is-invalid" : ""}" type="checkbox"
                                   id="${input.id()}" name="${input.name()}" value="true"
                                   checked="${"true".equals(input.value())}" aria-describedby="${input.describedBy(null)}">
                            <label class="form-check-label" for="${input.id()}">${input.label()}</label>
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @elseif("integer".equals(input.kind()))
                        <div class="mb-3">
                            <label class="form-label" for="${input.id()}">${input.label()}</label>
                            <input class="form-control${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                   name="${input.name()}" value="${input.value()}" inputmode="numeric"
                                   aria-describedby="${input.describedBy(null)}">
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @else
                        <div class="mb-3">
                            <label class="form-label" for="${input.id()}">${input.label()}</label>
                            <input class="form-control${input.invalid() ? " is-invalid" : ""}" id="${input.id()}"
                                   name="${input.name()}" value="${input.value()}"
                                   aria-describedby="${input.describedBy(null)}">
                            @template.admin.fragments.fieldProblem(input = input)
                        </div>
                    @endif
                @endfor
                <div class="d-flex flex-wrap gap-2">
                    <button id="editorial-save" class="btn btn-primary" type="submit">
                        <i class="bi bi-save me-1"></i>${page.creating() ? "Create" : "Save"}
                    </button>
                    <button id="editorial-preview-button" class="btn btn-outline-info" type="submit"
                            formaction="${page.previewPath()}" hx-post="${page.previewPath()}"
                            hx-target="#editorial-preview" hx-swap="innerHTML" hx-sync="closest form:replace">
                        <i class="bi bi-eye me-1"></i>Preview
                    </button>
                    <a id="editorial-discard" class="btn btn-outline-secondary" href="${page.discardPath()}" data-editorial-discard>
                        Discard changes
                    </a>
                </div>
            </form>
        </div>
        <div class="col-xl-5">
            <div id="editorial-preview" aria-live="polite">
                @if(page.preview() != null)
                    @template.admin.fragments.editorialPreview(preview = page.preview())
                @else
                    <p class="text-muted">Use Preview to see the unsaved draft as a simulated reader.</p>
                @endif
            </div>
        </div>
    </div>
`)
