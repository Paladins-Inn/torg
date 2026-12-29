<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The admin form of the system information (ADR-059), shared by the Torg Codex and the DCIS: one Markdown text per
     configured language, the first and the last day of the time window as date fields, and the version of a changed
     message. The application builds the view with SystemInformationViews.formView(...) and places the fragment in its
     own admin page. The form posts to form.action(); errors stand at their fields.

     form   the view of the form.
     text   the UI texts by key, for example SystemInformationTexts.forLocale(locale). --%>
@param de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormView form
@param java.util.function.Function<String, String> text

<form method="post" action="${form.action()}" class="torg-system-information-form" novalidate>
    @if(form.csrfParameter() != null)
        <input type="hidden" name="${form.csrfParameter()}" value="${form.csrfToken()}">
    @endif
    @if(form.version() != null)
        <input type="hidden" name="version" value="${form.version()}">
    @endif
    @for(var error : form.errors())
        <div class="invalid-feedback d-block mb-3" role="alert">${error}</div>
    @endfor

    <p class="form-text" id="system-information-text-hint">${text.apply("system-information.field.text.hint")}</p>
    @for(var field : form.texts())
        <div class="mb-3">
            <label for="${field.id()}" class="form-label">
                ${text.apply("system-information.field.text")} – <span lang="${field.language()}">${field.label()}</span>
                @if(field.required())
                    <span class="text-body-secondary small">(${text.apply("system-information.field.required")})</span>
                @endif
            </label>
            <textarea id="${field.id()}" name="texts[${field.language()}]" lang="${field.language()}" rows="4"
                      maxlength="${form.maxLength()}" required="${field.required()}"
                      class="form-control${field.error() != null ? " is-invalid" : ""}"
                      aria-invalid="${field.error() != null ? "true" : null}"
                      aria-describedby="system-information-text-hint${field.error() != null ? " " + field.id() + "-error" : ""}">${field.value()}</textarea>
            @if(field.error() != null)
                <div class="invalid-feedback" id="${field.id()}-error">${field.error()}</div>
            @endif
        </div>
    @endfor

    <div class="row g-3 mb-3">
        <div class="col-12 col-md-6">
            <label for="system-information-start" class="form-label">${text.apply("system-information.field.start")}</label>
            <input type="date" id="system-information-start" name="startDate" value="${form.startDate()}"
                   class="form-control${form.startError() != null ? " is-invalid" : ""}"
                   aria-invalid="${form.startError() != null ? "true" : null}"
                   aria-describedby="system-information-start-hint${form.startError() != null ? " system-information-start-error" : ""}">
            <div class="form-text" id="system-information-start-hint">${text.apply("system-information.field.start.hint")}</div>
            @if(form.startError() != null)
                <div class="invalid-feedback" id="system-information-start-error">${form.startError()}</div>
            @endif
        </div>
        <div class="col-12 col-md-6">
            <label for="system-information-end" class="form-label">${text.apply("system-information.field.end")}</label>
            <input type="date" id="system-information-end" name="endDate" value="${form.endDate()}"
                   class="form-control${form.endError() != null ? " is-invalid" : ""}"
                   aria-invalid="${form.endError() != null ? "true" : null}"
                   aria-describedby="system-information-end-hint${form.endError() != null ? " system-information-end-error" : ""}">
            <div class="form-text" id="system-information-end-hint">${text.apply("system-information.field.end.hint")}</div>
            @if(form.endError() != null)
                <div class="invalid-feedback" id="system-information-end-error">${form.endError()}</div>
            @endif
        </div>
    </div>

    <div class="d-flex flex-wrap gap-2">
        <button type="submit" class="btn btn-primary">
            <i class="bi bi-check-lg" aria-hidden="true"></i> ${text.apply("system-information.action.save")}
        </button>
        <a class="btn btn-outline-secondary" href="${form.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${text.apply("system-information.action.cancel")}</a>
    </div>
</form>
