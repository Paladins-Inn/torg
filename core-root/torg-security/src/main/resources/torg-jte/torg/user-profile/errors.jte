<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The error messages of a form (ADR-064); nothing if there are none.

     errors   the localized messages.
     t        the texts. --%>
@param java.util.List<String> errors
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

@if(!errors.isEmpty())
    <div class="alert alert-danger" role="alert" id="torg-up-errors" tabindex="-1">
        <strong>${t.text("user-profile.form.errors")}</strong>
        <ul class="mb-0">
            @for(var error : errors)
                <li>${error}</li>
            @endfor
        </ul>
    </div>
@endif
