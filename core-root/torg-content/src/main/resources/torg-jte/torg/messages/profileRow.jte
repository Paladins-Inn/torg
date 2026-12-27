<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The row of the profile button and the bell in the user block of a sidebar (ADR-024). Both together are exactly as
     wide as the other full-width buttons of the block: the bell stands directly at the right of the profile button,
     which takes the remaining width. A long name is cut off only visually. Without a name, the bell fills the row.

     text         the UI texts by key, for example MessageTexts.forLocale(locale).
     name         the name of the user profile; null for a user without a profile.
     href         the page of the own profile; null shows the name without a link.
     id           the id of the profile button; null for none.
     bell         whether the row has the bell.
     inSidebar    whether the row stands in a sidebar: the list of the bell then opens beside it; otherwise below the bell.
     buttonClass  the Bootstrap variant of both buttons. --%>
@param java.util.function.Function<String, String> text
@param String name = null
@param String href = null
@param String id = null
@param boolean bell = true
@param boolean inSidebar = true
@param String buttonClass = "btn-outline-light"

<div class="torg-profile-row" data-torg-profile-row>
    @if(name != null && href != null)
        <a class="btn btn-sm ${buttonClass} torg-profile-button" id="${id}" href="${href}"><i class="bi bi-person-circle me-1" aria-hidden="true"></i><span class="torg-profile-name">${name}</span><span class="visually-hidden">(${text.apply("messages.profile.open")})</span></a>
    @elseif(name != null)
        <span class="torg-profile-button small" id="${id}"><i class="bi bi-person-circle me-1" aria-hidden="true"></i><span class="torg-profile-name">${name}</span></span>
    @endif
    @if(bell)
        @template.torg.messages.bell(text = text, inSidebar = inSidebar, labelled = name == null, buttonClass = buttonClass)
    @endif
</div>
