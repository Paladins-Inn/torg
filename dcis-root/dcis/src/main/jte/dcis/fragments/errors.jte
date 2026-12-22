<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param java.util.List<String> errors
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

@if(!errors.isEmpty())
    <div class="alert alert-danger" role="alert">
        <strong>${t.text("form.errors")}</strong>
        <ul class="mb-0">
            @for(var error : errors)
                <li>${error}</li>
            @endfor
        </ul>
    </div>
@endif
