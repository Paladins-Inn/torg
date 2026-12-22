<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.CommanderView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("commander.heading", view.name()), content = @`
    <h1 class="h4 mb-4"><i class="bi bi-person-gear me-2" aria-hidden="true"></i>${t.text("commander.heading", view.name())}</h1>
    <ul class="nav nav-tabs mb-4" role="tablist">
        <li class="nav-item" role="presentation">
            <button class="nav-link active" id="dcis-tab-briefings" data-bs-toggle="tab" data-bs-target="#dcis-pane-briefings"
                    type="button" role="tab" aria-controls="dcis-pane-briefings" aria-selected="true">${t.text("commander.tab.activities")}</button>
        </li>
    </ul>
    <div class="tab-content">
        <div class="tab-pane fade show active" id="dcis-pane-briefings" role="tabpanel" aria-labelledby="dcis-tab-briefings" tabindex="0">
            @template.dcis.fragments.activityResults(view = view.activities())
        </div>
    </div>
`)
