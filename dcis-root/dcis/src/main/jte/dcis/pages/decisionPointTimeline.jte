<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The timeline of the decision points (ADR-062). The entries are an ordered list in chronological order, so a screen
     reader reads a plain list; the style sheet places them on the axis from the values of the server (TimelineLayout)
     on wide screens, and stacks them along a vertical axis below the breakpoint lg. The axis, its ticks, and the stems
     are decorative and hidden from assistive technology. Each entry is one link to the detail page: its name is the
     name and the date, its description names the factions; the colour is never the only carrier of the information. --%>
@param de.paladinsinn.torg.dcis.web.model.DecisionPointTimelineView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("decision-point.timeline.title"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-3">
        <h1 class="h4 mb-0"><i class="bi bi-bar-chart-steps me-2" aria-hidden="true"></i>${t.text("decision-point.timeline.heading")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            <a class="btn btn-outline-secondary" href="${view.listUrl()}"><i class="bi bi-grid me-1" aria-hidden="true"></i>${t.text("decision-point.timeline.list")}</a>
        </div>
    </div>

    @if(view.entries().isEmpty())
        <p class="text-muted" id="dcis-timeline-empty">${t.text("decision-point.timeline.empty")}</p>
    @else
        <p class="small mb-3" id="dcis-timeline-help">${t.text("decision-point.timeline.help")}</p>
        <div class="dcis-timeline">
            <div class="dcis-timeline-scroll" role="region" tabindex="0" aria-label="${t.text("decision-point.timeline.region")}" aria-describedby="dcis-timeline-help">
                <div class="dcis-timeline-track" style="${view.trackStyle()}">
                    <div class="dcis-timeline-area">
                        <div class="dcis-timeline-axis" aria-hidden="true">
                            @for(var tick : view.ticks())
                                <span class="dcis-timeline-tick" style="--dcis-tl-x: ${tick.position()};">${tick.label()}</span>
                            @endfor
                        </div>
                        <ol class="dcis-timeline-entries">
                            @for(var entry : view.entries())
                                <li class="dcis-timeline-entry ${entry.above() ? "dcis-timeline-above" : "dcis-timeline-below"} ${entry.cssClass()}"
                                    style="--dcis-tl-x: ${entry.position()}; --dcis-tl-level: ${entry.level()};" data-id="${entry.id()}">
                                    <span class="dcis-timeline-stem" aria-hidden="true"></span>
                                    <a class="dcis-timeline-box" href="${entry.url()}" aria-label="${entry.label()}" aria-describedby="dcis-timeline-factions-${entry.id()}">
                                        <span class="dcis-timeline-name">${entry.name()}</span>
                                        <span class="dcis-timeline-meta">
                                            @if(entry.ced() != null)<span class="dcis-ced fw-semibold">${t.text("ced.short")} ${entry.ced()}</span>@endif
                                            <time datetime="${entry.isoDate()}">${entry.date()}</time>
                                            @if(entry.stateLabel() != null)<span class="dcis-timeline-state">${entry.stateLabel()}</span>@endif
                                            <span class="dcis-timeline-badges">
                                                @for(var badge : entry.badges())
                                                    @if(badge.logoUrl() != null)
                                                        <img class="dcis-timeline-badge" src="${badge.logoUrl()}" alt="${badge.label()}" title="${badge.label()}" width="20" height="20" loading="lazy">
                                                    @else
                                                        <span class="dcis-timeline-badge-text" title="${badge.label()}">${badge.label()}</span>
                                                    @endif
                                                @endfor
                                            </span>
                                        </span>
                                        <span class="visually-hidden" id="dcis-timeline-factions-${entry.id()}">${entry.factions()}@if(entry.stateLabel() != null). ${entry.stateLabel()}@endif</span>
                                    </a>
                                </li>
                            @endfor
                        </ol>
                    </div>
                </div>
            </div>
        </div>
    @endif
`)
