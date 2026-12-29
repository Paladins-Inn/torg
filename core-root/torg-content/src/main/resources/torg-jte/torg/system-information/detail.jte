<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail view of a system information (ADR-059), shared by the Torg Codex and the DCIS: state, time window,
     timestamps, and the rendered text of each language, with links to the form and back, and for the current message
     a delete button with a Bootstrap confirmation dialog. The application builds the view with SystemInformationViews.detail(...).

     view   the view; the texts are sanitised HTML, the timestamps formatted by the application.
     text   the UI texts by key, for example SystemInformationTexts.forLocale(locale). --%>
@param de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationDetailView view
@param java.util.function.Function<String, String> text

<article class="card border-0 shadow-sm torg-system-information-detail">
    <div class="card-body">
        <dl class="row mb-4">
            <dt class="col-sm-3">${text.apply("system-information.status")}</dt>
            <dd class="col-sm-9">
                <span class="badge ${view.current() ? "text-bg-primary" : "text-bg-secondary"}">
                    ${text.apply(view.current() ? "system-information.status.current" : "system-information.status.archived")}
                </span>
                <span class="badge ${view.shown() ? "text-bg-success" : "text-bg-light border"}">
                    ${text.apply(view.shown() ? "system-information.status.shown" : "system-information.status.hidden")}
                </span>
            </dd>
            <dt class="col-sm-3">${text.apply("system-information.field.start")}</dt>
            <dd class="col-sm-9">${view.start() != null ? view.start() : text.apply("system-information.value.no-start")}</dd>
            <dt class="col-sm-3">${text.apply("system-information.field.end")}</dt>
            <dd class="col-sm-9">${view.end() != null ? view.end() : text.apply("system-information.value.no-end")}</dd>
            <dt class="col-sm-3">${text.apply("system-information.detail.author")}</dt>
            <dd class="col-sm-9">${view.author() != null ? view.author() : text.apply("system-information.value.no-author")}</dd>
            <dt class="col-sm-3">${text.apply("system-information.detail.created")}</dt>
            <dd class="col-sm-9">${view.created()}</dd>
            <dt class="col-sm-3">${text.apply("system-information.detail.modified")}</dt>
            <dd class="col-sm-9">${view.modified()}</dd>
            @if(view.archived() != null)
                <dt class="col-sm-3">${text.apply("system-information.detail.archived")}</dt>
                <dd class="col-sm-9">${view.archived()}</dd>
            @endif
        </dl>

        <h2 class="h5">${text.apply("system-information.detail.texts")}</h2>
        @for(var block : view.texts())
            <section class="border rounded p-3 mb-3" lang="${block.language()}"
                     aria-labelledby="system-information-text-${block.language()}">
                <h3 class="h6 text-body-secondary" id="system-information-text-${block.language()}">${block.label()}</h3>
                <div class="torg-system-information-text">$unsafe{block.html()}</div>
            </section>
        @endfor

        <div class="d-flex flex-wrap gap-2">
            <a class="btn btn-primary" href="${view.editUrl()}">
                <i class="bi bi-pencil" aria-hidden="true"></i> ${text.apply("system-information.action.edit")}
            </a>
            @if(view.deleteAction() != null)
                <button type="button" class="btn btn-outline-danger" data-bs-toggle="modal"
                        data-bs-target="#system-information-delete-modal">
                    <i class="bi bi-trash" aria-hidden="true"></i> ${text.apply("system-information.action.delete")}
                </button>
            @endif
            <a class="btn btn-outline-secondary" href="${view.backUrl()}"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${text.apply("system-information.action.back")}</a>
        </div>
    </div>
</article>

@if(view.deleteAction() != null)
    <div class="modal fade" id="system-information-delete-modal" tabindex="-1"
         aria-labelledby="system-information-delete-title" aria-hidden="true">
        <div class="modal-dialog">
            <form method="post" action="${view.deleteAction()}" class="modal-content">
                @if(view.csrfParameter() != null)
                    <input type="hidden" name="${view.csrfParameter()}" value="${view.csrfToken()}">
                @endif
                <div class="modal-header">
                    <h2 class="modal-title h5" id="system-information-delete-title">${text.apply("system-information.action.delete")}</h2>
                    <button type="button" class="btn-close" data-bs-dismiss="modal"
                            aria-label="${text.apply("system-information.action.cancel")}"></button>
                </div>
                <div class="modal-body">${text.apply("system-information.delete.confirm")}</div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${text.apply("system-information.action.cancel")}</button>
                    <button type="submit" class="btn btn-danger"><i class="bi bi-trash me-1" aria-hidden="true"></i>${text.apply("system-information.action.delete")}</button>
                </div>
            </form>
        </div>
    </div>
@endif
