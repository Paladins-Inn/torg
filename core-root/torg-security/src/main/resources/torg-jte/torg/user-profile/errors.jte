<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The error messages of a form (ADR-064); nothing if there are none. The summary takes the focus when the page loads
     (autofocus, without a script of the application), so a keyboard or screen-reader user starts at the errors
     (A11Y-16).

     errors   the localized messages.
     t        the texts.
     links    the ids of the inputs of the messages (message to id): the message links to its input. A script of the
              application can move the focus with data-torg-error-field where the input is replaced by a control. --%>
@param java.util.List<String> errors
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t
@param java.util.Map<String, String> links = java.util.Map.of()

@if(!errors.isEmpty())
    <div class="alert alert-danger" role="alert" id="torg-up-errors" tabindex="-1" autofocus>
        <strong>${t.text("user-profile.form.errors")}</strong>
        <ul class="mb-0">
            @for(var error : errors)
                @if(links.get(error) != null)
                    <li><a class="alert-link" href="#${links.get(error)}" data-torg-error-field="${links.get(error)}">${error}</a></li>
                @else
                    <li>${error}</li>
                @endif
            @endfor
        </ul>
    </div>
@endif
