<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The bar of the system information (ADR-059), shared by the Torg Codex and the DCIS: a fixed bar like a menu bar at
     the top of the screen above the content, for all visitors. The application places it in its layout directly above
     the content and passes SystemInformationBar.forLocale(locale) or null; without a message nothing is rendered.

     bar       the message to show: sanitised HTML and its language; null for none.
     label     the accessible name of the region, for example the text system-information.bar.label.
     cssClass  the classes of the bar; the default is a sticky bar in the warning colour of the theme. --%>
@param de.paladinsinn.torg.core.content.systeminformation.SystemInformationBarView bar = null
@param String label = "System information"
@param String cssClass = "torg-system-information sticky-top text-bg-warning border-bottom shadow-sm"

@if(bar != null)
<div class="${cssClass}" role="region" aria-label="${label}" id="torg-system-information">
    <div class="container-fluid d-flex align-items-start gap-2 py-2">
        <i class="bi bi-megaphone-fill flex-shrink-0 mt-1" aria-hidden="true"></i>
        <div class="torg-system-information-text flex-grow-1 small" lang="${bar.language()}">
            $unsafe{bar.html()}
        </div>
    </div>
</div>
@endif
