<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The editing page of an article in one language (ADR-065). The page is one form, and each button sends all of it to
     its own address (formaction), so no action loses unsaved text; the page works without JavaScript. The script
     cen-editor.js adds the Markdown editor, the drop of images into the text, the insertion at the cursor, the link
     search, and the warning about unsaved text.

     The results of the actions come from events and stand in the toast region of the layout, one for each change; a
     concurrent change and a notice about the source are toasts as well (ADR-024). The error summary, the question before a deletion, and the box of a concurrent change with the stored text stay in the page and take
     the focus (data-cen-focus). The box of the notice stays as well, because it holds the button that acknowledges it.
     The fields carry the language of the variant.

     The form holds both columns: the text and the images on the left, the source facts, the links, and the upload of a new
     image on the right.
     On a narrow screen they follow each other in this order, and the action bar stays below all of them. --%>
@param de.paladinsinn.torg.cen.web.editor.EditArticlePage page

!{var frame = page.frame();}
!{var t = page.t();}
!{var ctx = frame.page().ctx();}
!{var form = page.form();}
@template.cen.layout.page(frame = frame.page(), head = @`<link rel="stylesheet" href="${ctx}/webjars/easymde/dist/easymde.min.css">`,
    content = @`
    <h1 class="cen-page-title">${frame.page().title()}</h1>
    <p id="cen-article-state" tabindex="-1">${page.state()}
        @if(page.publicUrl() != null)
            <a href="${page.publicUrl()}">${t.text("editor.public-page")}</a>
        @endif
    </p>
    @if(!page.errors().isEmpty())
        <div class="cen-alert" id="cen-error-summary" tabindex="-1" data-cen-focus role="group" aria-labelledby="cen-error-heading">
            <h2 id="cen-error-heading">${t.text("editor.errors")}</h2>
            <ul>
                @for(var error : page.errors())
                    <li><a href="#${error.field()}">${error.text()}</a></li>
                @endfor
            </ul>
        </div>
    @endif
    @if(page.conflict() != null)
        <div class="cen-alert" id="cen-conflict" tabindex="-1" data-cen-focus role="group" aria-labelledby="cen-conflict-heading">
            <h2 id="cen-conflict-heading">${t.text("editor.conflict.title")}</h2>
            <p data-torg-message="warning" data-torg-message-title="${t.text("editor.conflict.title")}">${page.conflict()}</p>
            @if(page.stored() != null)
                <details open>
                    <summary>${t.text("editor.conflict.stored")}</summary>
                    @template.cen.fragments.storedText(t = t, prefix = "cen-stored", stored = page.stored())
                </details>
            @endif
        </div>
    @endif
    @if(page.notice() != null && !page.result() && page.errors().isEmpty() && page.conflict() == null)
        <div hidden data-torg-message="warning" data-torg-message-title="${t.text("editor.notice")}">${page.notice()}</div>
    @endif
    <nav aria-label="${t.text("editor.languages")}">
        <ul class="cen-language-tabs">
            @for(var language : page.languages())
                <li><a class="cen-language-tab" href="${language.href()}" aria-current="${language.current() ? "page" : null}">
                    <img src="${language.flagUrl()}" alt="${language.label()}" lang="${language.tag()}" width="32" height="24">
                    <span class="cen-language-status">${language.status()}</span></a></li>
            @endfor
        </ul>
    </nav>
    <p class="cen-jump"><a href="#cen-source">${t.text("editor.source.jump")}</a></p>
    <form id="cen-article-form" class="cen-editor-form" method="post" action="${page.path()}/save" enctype="multipart/form-data"
          novalidate data-cen-editor data-cen-inline-url="${page.path()}/images/inline"
          data-cen-links-url="${ctx}/editor/links" data-cen-codex-url="${ctx}/editor/codex-link"
          data-cen-session-url="${ctx}/editor/session" data-cen-unsaved="${page.unsaved() ? "true" : null}"
          data-text-uploading="${t.text("editor.js.uploading")}"
          data-text-image-inserted="${t.text("editor.js.image-inserted")}"
          data-text-image-inserted-alt="${t.text("editor.js.image-inserted-alt")}"
          data-text-link-inserted="${t.text("editor.js.link-inserted")}"
          data-text-too-large="${t.text("editor.error.image-invalid")}"
          data-text-failed="${t.text("editor.js.failed")}">
        <%-- The first button of a form is the one of the Enter key. --%>
        <button type="submit" class="visually-hidden" tabindex="-1" aria-hidden="true"></button>
        <input type="hidden" name="${frame.csrfName()}" value="${frame.csrfToken()}">
        <%-- What this page shows: the server refuses a change and a release if the state or the notice is another one now
             (ADR-065). --%>
        <input type="hidden" name="state" value="${page.seen().state().name()}">
        <input type="hidden" name="notice" value="${page.seen().notice() == null ? "" : page.seen().notice().name()}">
        <input type="hidden" name="language" value="${form.language()}">
        @if(page.assist().aiAssisted())
            <%-- The form holds AI output; saving records it in the variant (ADR-071). --%>
            <input type="hidden" name="aiAssisted" value="true">
        @endif
        @if(page.assist().asked())
            <div class="cen-alert" id="cen-formulate-question" tabindex="-1" data-cen-focus role="group" aria-labelledby="cen-formulate-heading">
                <h2 id="cen-formulate-heading">${t.text("editor.ai.formulate.question")}</h2>
                <p>${t.text("editor.ai.formulate.question.text")}</p>
                <div class="cen-button-row">
                    <button type="submit" class="btn cen-button-primary" id="cen-formulate-confirm" name="formulation" value="confirm" formaction="${page.path()}/formulate"><i class="bi bi-stars me-1" aria-hidden="true"></i>${t.text("editor.ai.formulate.confirm")}</button>
                    <button type="submit" class="btn cen-button" id="cen-formulate-cancel" name="formulation" value="cancel" formaction="${page.path()}/formulate"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("editor.ai.formulate.cancel")}</button>
                </div>
            </div>
        @endif
        @if(page.deletion() != null && page.deletion().asked())
            <div class="cen-alert" id="cen-delete-variant-question" tabindex="-1" data-cen-focus role="group" aria-labelledby="cen-delete-variant-heading">
                <h2 id="cen-delete-variant-heading">${page.deletion().question()}</h2>
                <p>${t.text("editor.delete-variant.text")}</p>
                @if("en".equals(form.language()))
                    <p>${t.text("editor.delete-variant.english")}</p>
                @endif
                <div class="cen-button-row">
                    <button type="submit" class="btn cen-button-danger" id="cen-delete-variant-confirm" name="deletion" value="confirm" formaction="${page.path()}/delete-variant"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("editor.delete-variant.confirm")}</button>
                    <button type="submit" class="btn cen-button" id="cen-delete-variant-cancel" name="deletion" value="cancel" formaction="${page.path()}/delete-variant"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("editor.delete-variant.cancel")}</button>
                </div>
            </div>
        @endif
        <div class="cen-editor-columns">
            <div class="cen-editor-main">
                @if(page.notice() != null)
                    <div class="cen-alert" role="group" aria-label="${t.text("editor.notice")}">
                        <p>${page.notice()}</p>
                        <button type="submit" class="btn btn-sm cen-button" formaction="${page.path()}/acknowledge"><i class="bi bi-check2-circle me-1" aria-hidden="true"></i>${t.text("editor.action.acknowledge")}</button>
                    </div>
                @endif
                <div class="mb-3">
                    <label class="form-label" for="f-title">${t.text("editor.field.title")} <span class="torg-field-note">${t.text("editor.required")}</span></label>
                    <input class="form-control" type="text" id="f-title" name="title" value="${form.title()}" maxlength="200" lang="${form.language()}"
                           aria-describedby="${page.describedBy(null, "f-title")}" aria-invalid="${page.error("f-title") != null ? "true" : null}">
                    @template.cen.fragments.fieldError(id = "f-title", error = page.error("f-title"))
                    @template.cen.fragments.translateControl(t = t, page = page, field = "title")
                </div>
                !{var editorTexts = de.paladinsinn.torg.core.content.markdown.MarkdownEditorTexts.forLocale(t.locale());}
                @template.torg.markdown.markdownEditor(view = page.teaser(), text = editorTexts)
                @template.cen.fragments.translateControl(t = t, page = page, field = "teaser")
                @template.torg.markdown.markdownEditor(view = page.text(), text = editorTexts)
                @template.cen.fragments.translateControl(t = t, page = page, field = "text")
                <p class="cen-field-error" id="cen-inline-error" hidden></p>

                <section class="cen-editor-section" aria-labelledby="cen-images-heading">
                    <h2 id="cen-images-heading">${t.text("editor.images")}</h2>
                    <p class="form-text" id="cen-insert-alt-help">${t.text("editor.image.insert-alt.hint")}</p>
                    <div role="radiogroup" aria-label="${t.text("editor.image.title-image")}"
                         aria-describedby="${page.describedBy(null, "f-title-image-none")}">
                        <div class="form-check mb-3">
                            <input class="form-check-input" type="radio" name="titleImage" id="f-title-image-none" value="" checked="${form.titleImage() == null}">
                            <label class="form-check-label" for="f-title-image-none">${t.text("editor.image.no-title")}</label>
                            @template.cen.fragments.fieldError(id = "f-title-image-none", error = page.error("f-title-image-none"))
                        </div>
                        <ul class="cen-image-list" id="cen-image-list">
                            @for(var image : page.images())
                                @template.cen.fragments.imageItem(item = image)
                            @endfor
                        </ul>
                    </div>
                    <div class="mb-3">
                        <label class="form-label" for="f-title-image-alt">${t.text("editor.field.title-image-alt")}</label>
                        <input class="form-control" type="text" id="f-title-image-alt" name="titleImageAlt" value="${form.titleImageAlt()}" maxlength="250"
                               lang="${form.language()}" aria-describedby="${page.describedBy("f-title-image-alt-help", "f-title-image-alt")}"
                               aria-invalid="${page.error("f-title-image-alt") != null ? "true" : null}">
                        <div class="form-text" id="f-title-image-alt-help">${t.text("editor.field.title-image-alt.hint")}</div>
                        @template.cen.fragments.fieldError(id = "f-title-image-alt", error = page.error("f-title-image-alt"))
                        @template.cen.fragments.translateControl(t = t, page = page, field = "title-image-alt")
                    </div>
                </section>
                @if(!page.assist().proposals().isEmpty())
                    <%-- The translations of the AI service wait here for the decision of the editor (ADR-071). Saving one
                         stores it in the field of its language; existing text goes only with the confirmation. --%>
                    <section class="cen-editor-section cen-proposals" id="cen-proposals" tabindex="-1" aria-labelledby="cen-proposals-heading">
                        <h2 id="cen-proposals-heading">${t.text("editor.ai.proposals")}</h2>
                        <p class="form-text">${t.text("editor.ai.proposals.hint")}</p>
                        @for(var proposal : page.assist().proposals())
                            <div class="mb-3 cen-proposal">
                                <label class="form-label" for="${proposal.id()}">${proposal.label()}</label>
                                <textarea class="form-control" id="${proposal.id()}" name="${proposal.name()}" rows="4" lang="${proposal.language()}"
                                          aria-describedby="${proposal.error() != null ? proposal.id() + "-error" : null}" aria-invalid="${proposal.error() != null ? "true" : null}">${proposal.text()}</textarea>
                                @template.cen.fragments.fieldError(id = proposal.id(), error = proposal.error())
                                @if(proposal.replaces() != null)
                                    <details class="mt-1">
                                        <summary>${t.text("editor.ai.proposal.existing")}</summary>
                                        <p class="cen-source-text" lang="${proposal.language()}">${proposal.replaces()}</p>
                                    </details>
                                    <div class="form-check">
                                        <input class="form-check-input" type="checkbox" id="${proposal.id()}-replace" name="${proposal.replaceName()}" value="true">
                                        <label class="form-check-label" for="${proposal.id()}-replace">${t.text("editor.ai.proposal.replace")}</label>
                                    </div>
                                @endif
                                <button type="submit" class="btn btn-sm cen-button mt-1" name="apply" value="${proposal.apply()}" formaction="${page.path()}/translations/apply"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text("editor.ai.proposal.apply")}</button>
                            </div>
                        @endfor
                    </section>
                @endif
                @if(page.deletion() != null && !page.deletion().asked())
                    <section class="cen-editor-section" aria-labelledby="cen-delete-variant-section">
                        <h2 id="cen-delete-variant-section">${t.text("editor.delete-variant.title")}</h2>
                        <p class="form-text" id="cen-delete-variant-help">${t.text("editor.delete-variant.hint")}</p>
                        <button type="submit" class="btn cen-button-danger" id="cen-delete-variant" formaction="${page.path()}/delete-variant" aria-describedby="cen-delete-variant-help"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("editor.delete-variant.ask")}</button>
                    </section>
                @endif
            </div>
            <div class="cen-editor-side">
                <aside class="cen-source" id="cen-source" tabindex="-1" aria-labelledby="cen-source-heading">
                    <h2 id="cen-source-heading">${t.text("editor.source")}</h2>
                    <dl class="cen-facts cen-facts-stacked">
                        @for(var fact : page.source().facts())
                            <div><dt>${fact.name()}</dt><dd>${fact.value()}</dd></div>
                        @endfor
                    </dl>
                    @if(page.source().summary() != null)
                        <h3>${t.text("editor.source.summary")}</h3>
                        <p class="cen-source-text">${page.source().summary()}</p>
                    @endif
                    @if(page.source().longText() != null)
                        <h3>${t.text("editor.source.long-text")}</h3>
                        <p class="cen-source-text">${page.source().longText()}</p>
                    @endif
                    @if(!page.source().team().isEmpty())
                        <h3>${t.text("editor.source.team")}</h3>
                        <ul class="cen-source-team">
                            @for(var member : page.source().team())
                                <li><a href="${member.dcisUrl()}">${member.name()}</a>
                                    @if(member.outcome() != null) (${member.outcome()})@endif
                                    <span class="form-text">${member.aiConsent()}</span>
                                    @if(member.description() != null)
                                        <p class="cen-source-text">${member.description()}</p>
                                    @endif
                                </li>
                            @endfor
                        </ul>
                    @endif
                    <ul class="cen-source-links">
                        <li><a href="${page.source().dcisUrl()}">${t.text("editor.source.dcis")}</a></li>
                        @if(page.source().imageUrl() != null)
                            <li>${t.text("editor.source.image")} <code class="cen-code">${page.source().imageUrl()}</code></li>
                        @endif
                    </ul>
                    @if(page.assist().formulate())
                        <%-- The formulation with the AI service (ADR-071): the editor sees beforehand what goes to it. --%>
                        <section class="cen-ai" aria-labelledby="cen-ai-heading">
                            <h3 id="cen-ai-heading">${t.text("editor.ai.formulate.title")}</h3>
                            <p class="form-text" id="cen-ai-hint">${t.text("editor.ai.formulate.hint")}</p>
                            <details>
                                <summary>${t.text("editor.ai.formulate.data")}</summary>
                                <pre class="cen-ai-data">${page.assist().data()}</pre>
                                @if(page.assist().omitted() != null)
                                    <p class="form-text">${page.assist().omitted()}</p>
                                @endif
                            </details>
                            <button type="submit" class="btn cen-button" id="cen-formulate" formaction="${page.path()}/formulate" aria-describedby="cen-ai-hint"><i class="bi bi-stars me-1" aria-hidden="true"></i>${t.text("editor.ai.formulate")}</button>
                        </section>
                    @endif
                    @if(page.original() != null)
                        <details>
                            <summary>${t.text("editor.original")}</summary>
                            @template.cen.fragments.storedText(t = t, prefix = "cen-original", stored = page.original())
                        </details>
                    @endif
                </aside>
                <section class="cen-editor-section cen-links" aria-labelledby="cen-links-heading">
                    <h2 id="cen-links-heading">${t.text("editor.links")}</h2>
                    <label class="form-label" for="cen-link-query">${t.text("editor.link.dcis")}</label>
                    <div class="cen-input-row">
                        <input class="form-control" type="search" id="cen-link-query" name="linkQuery" value="${page.linkQuery()}" autocomplete="off" aria-describedby="cen-link-help">
                        <button type="submit" class="btn cen-button" id="cen-link-search" formaction="${page.path()}/links"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("editor.link.search")}</button>
                    </div>
                    <p class="form-text" id="cen-link-help">${t.text("editor.link.dcis.hint")}</p>
                    <p id="cen-consent-hint">${t.text("editor.link.consent")}</p>
                    <div id="cen-link-results">
                        @if(page.links() != null)
                            @template.cen.fragments.linkResults(links = page.links())
                        @endif
                    </div>
                    <fieldset>
                        <legend>${t.text("editor.link.codex")}</legend>
                        <label class="form-label" for="f-codex-url">${t.text("editor.link.codex.url")}</label>
                        <input class="form-control mb-2" type="url" id="f-codex-url" name="codexUrl" value="${page.codexLink().url()}" autocomplete="off"
                               aria-describedby="${page.describedBy(null, "f-codex-url")}" aria-invalid="${page.error("f-codex-url") != null ? "true" : null}">
                        @template.cen.fragments.fieldError(id = "f-codex-url", error = page.error("f-codex-url"))
                        <label class="form-label" for="f-codex-text">${t.text("editor.link.codex.text")}</label>
                        <input class="form-control mb-2" type="text" id="f-codex-text" name="codexText" value="${page.codexLink().text()}" lang="${form.language()}">
                        <button type="submit" class="btn cen-button" id="cen-codex-insert" formaction="${page.path()}/links"><i class="bi bi-link-45deg me-1" aria-hidden="true"></i>${t.text("editor.link.codex.insert")}</button>
                        @if(page.codexLink().markdown() != null)
                            <p class="form-text">${t.text("editor.link.copy")} <code class="cen-code">${page.codexLink().markdown()}</code></p>
                        @endif
                    </fieldset>
                </section>
                <fieldset class="cen-new-image">
                    <legend>${t.text("editor.image.add")}</legend>
                    @template.torg.images.imageField(view = page.newImage(),
                        text = de.paladinsinn.torg.core.content.image.web.ImageFieldTexts.forLocale(t.locale()))
                    <button type="submit" class="btn cen-button" formaction="${page.path()}/images"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("editor.action.add-image")}</button>
                </fieldset>
            </div>
        </div>

        @if(page.assist().labelSwitch())
            <%-- The switch of the AI label (ADR-071); the marker tells the server that the page showed it. --%>
            <div class="form-check cen-ai-switch">
                <input type="hidden" name="aiLabel" value="present">
                <input class="form-check-input" type="checkbox" id="f-ai-label" name="aiLabelShown" value="true" checked="${page.assist().labelShown()}" aria-describedby="f-ai-label-help">
                <label class="form-check-label" for="f-ai-label">${t.text("editor.ai.label")}</label>
                <div class="form-text" id="f-ai-label-help">${t.text("editor.ai.label.hint")}</div>
            </div>
        @endif
        <div class="cen-action-bar" role="group" aria-label="${t.text("editor.actions")}">
            <button type="submit" class="btn cen-button-primary" id="cen-save"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${t.text(page.actions().withdraw() ? "editor.action.save-public" : "editor.action.save")}</button>
            <button type="submit" class="btn cen-button" id="cen-preview" formaction="${page.path()}/preview" formtarget="_blank" data-cen-keeps-form><i class="bi bi-eye me-1" aria-hidden="true"></i>${t.text("editor.action.preview")}</button>
            @if(page.actions().release())
                <button type="submit" class="btn cen-button" id="cen-release" formaction="${page.path()}/release"><i class="bi bi-send me-1" aria-hidden="true"></i>${t.text("editor.action.release")}</button>
            @endif
            @if(page.actions().withdraw())
                <button type="submit" class="btn cen-button-danger" id="cen-withdraw" formaction="${page.path()}/withdraw"><i class="bi bi-eye-slash me-1" aria-hidden="true"></i>${t.text("editor.action.withdraw")}</button>
            @endif
        </div>
    </form>
    <%-- The changes of the article (ADR-066) with the shared fragments of torg-persistence, loaded when the reader opens
         them; outside the form, so they never touch unsaved text. --%>
    <details class="cen-editor-section cen-history" id="cen-history" hx-get="${page.path()}/history" hx-trigger="toggle once"
             hx-target="#cen-history-slot" hx-swap="innerHTML">
        <summary>${t.text("editor.history")}</summary>
        <div id="cen-history-slot"></div>
    </details>
`, scripts = @`
    <script src="${ctx}/webjars/htmx.org/dist/htmx.min.js" defer></script>
    <script src="${ctx}/webjars/easymde/dist/easymde.min.js" defer></script>
    <script src="${ctx}/torg/js/markdown-editor.js" defer></script>
    <script src="${ctx}/torg/js/image-field.js" defer></script>
    <script type="module" src="${ctx}/torg/js/image-framing.js"></script>
    <script src="${ctx}/js/cen-editor.js" defer></script>
`)
