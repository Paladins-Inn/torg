<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The error text at a field of a refused form (ADR-064, A11Y-16); nothing for a valid field. The field names it with
     aria-describedby (UserProfileFieldErrors.describedBy).

     errors   the errors of the form.
     id       the id of the field. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileFieldErrors errors
@param String id

@if(errors.text(id) != null)
    <div class="invalid-feedback d-block" id="${id}-error">${errors.text(id)}</div>
@endif
