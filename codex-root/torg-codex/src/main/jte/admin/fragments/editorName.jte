<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.EditorRow row
@param de.paladinsinn.torg.codex.web.notification.CsrfViewModel csrf

!{var input = "editor-" + row.id() + "-displayName";}
<form class="row g-2 align-items-start mb-2" id="editor-${row.id().toString()}" method="post"
      action="/admin/editors/${row.id().toString()}">
    @if(csrf != null)
        <input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">
    @endif
    <div class="col-12 col-md-6">
        <label class="visually-hidden" for="${input}">Display name</label>
        <input class="form-control ${row.problem() != null ? "is-invalid" : ""}" id="${input}" name="displayName"
               value="${row.value()}" maxlength="${de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames.MAX_LENGTH}"
               required aria-describedby="${row.problem() != null ? input + "-problem" : null}">
        @if(row.problem() != null)
            <div class="invalid-feedback d-block" id="${input}-problem" data-field="displayName">${row.problem()}</div>
        @endif
    </div>
    <div class="col-auto">
        <button class="btn btn-primary" type="submit"><i class="bi bi-check-lg me-1"></i>Save</button>
    </div>
</form>
