<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The news ticker of the main page (ADR-065, WCAG 2.2.2). It is a plain list, not a live region, so a screen reader
     reads it once like any other list. Without JavaScript and for prefers-reduced-motion it is a static list.
     cen-ticker.js starts the movement and shows the pause button; the movement also stops while the pointer rests on
     the ticker or the focus is in it. The button keeps its name and tells its state with aria-pressed.

     t        the texts of the page.
     entries  the entries: kind and name of the source objects.
     seconds  the duration of one pass in seconds. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param java.util.List<de.paladinsinn.torg.cen.web.TickerEntry> entries
@param int seconds

<section class="cen-ticker" aria-labelledby="cen-ticker-label" data-cen-ticker data-cen-ticker-seconds="${seconds}">
    <h2 id="cen-ticker-label" class="cen-ticker-label">${t.text("ticker.label")}</h2>
    <div class="cen-ticker-window">
        <ul class="cen-ticker-items">
            @for(var entry : entries)
                <li class="cen-ticker-item"><span class="cen-ticker-kind">${entry.kind()}:</span> ${entry.name()}</li>
            @endfor
        </ul>
    </div>
    <button type="button" class="cen-ticker-toggle" aria-pressed="false" data-cen-ticker-toggle hidden>
        <i class="bi bi-pause-fill cen-ticker-icon-pause" aria-hidden="true"></i>
        <i class="bi bi-play-fill cen-ticker-icon-play" aria-hidden="true"></i>
        <span>${t.text("ticker.pause")}</span>
    </button>
</section>
