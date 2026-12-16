<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.DetailView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = view.name(), content = @`
    <h1 class="h4 mb-4"><i class="bi bi-person me-2"></i>${t.text("detail.heading")}</h1>

    <div class="row g-4 mb-4">
        <div class="col-12 col-md-4 col-lg-3">
            <div class="dcis-portrait dcis-portrait-large">
                @if(view.portraitSrc() != null)
                    <img src="${view.portraitSrc()}" alt="${t.text("portrait.alt", view.name())}" referrerpolicy="no-referrer">
                @else
                    <i class="bi bi-person-badge" aria-hidden="true"></i>
                @endif
            </div>
        </div>
        <div class="col-12 col-md-8 col-lg-9">
            <dl class="row dcis-facts">
                <dt class="col-sm-4">${t.text("operative.id")}</dt><dd class="col-sm-8"><code>${view.id()}</code></dd>
                <dt class="col-sm-4">${t.text("operative.name")}</dt><dd class="col-sm-8">${view.name()}</dd>
                @if(view.owner() != null)
                    <dt class="col-sm-4">${t.text("operative.player")}</dt><dd class="col-sm-8">${view.owner()}</dd>
                @endif
                <dt class="col-sm-4">${t.text("operative.cosm")}</dt><dd class="col-sm-8">${view.cosm()}</dd>
                <dt class="col-sm-4">${t.text("operative.occupation")}</dt><dd class="col-sm-8">${view.occupation() == null ? "" : view.occupation()}</dd>
                <dt class="col-sm-4">${t.text("operative.xp")}</dt><dd class="col-sm-8">${view.xp()}</dd>
                <dt class="col-sm-4">${t.text("operative.status")}</dt><dd class="col-sm-8">${view.status()}</dd>
                <dt class="col-sm-4">${t.text("operative.hired")}</dt><dd class="col-sm-8">${view.hired()}</dd>
                <dt class="col-sm-4">${t.text("operative.modified")}</dt><dd class="col-sm-8">${view.modified()}</dd>
                <dt class="col-sm-4">${t.text("operative.retired")}</dt><dd class="col-sm-8">${view.retiredAt()}</dd>
            </dl>
            @if(view.canEdit())
                <a class="btn btn-primary" href="${view.editUrl()}"><i class="bi bi-pencil me-1"></i>${t.text("action.edit")}</a>
            @endif
        </div>
    </div>

    <section class="mb-4" aria-labelledby="detail-description">
        <h2 class="h5" id="detail-description">${t.text("operative.description")}</h2>
        <div class="card"><div class="card-body dcis-text">${view.description() == null ? "" : view.description()}</div></div>
    </section>

    @if(view.notes() != null)
        <section class="mb-4" aria-labelledby="detail-notes">
            <h2 class="h5" id="detail-notes">${t.text("operative.notes")}</h2>
            <p class="small text-muted">${t.text("operative.notes.hint")}</p>
            <div class="card"><div class="card-body dcis-text">${view.notes()}</div></div>
        </section>
    @endif
`)
