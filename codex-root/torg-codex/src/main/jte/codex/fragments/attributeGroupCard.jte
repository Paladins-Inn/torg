<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.AttributeGroupViewModel group
@param String extraClass = ""

<div class="card shadow-sm${extraClass.isEmpty() ? "" : " " + extraClass}">
    <div class="card-header fw-semibold">${group.title()}</div>
    <dl class="card-body mb-0 row g-2 small">
        @for(var item : group.items())
            <dt class="col-5 text-muted">${item.label()}</dt>
            <dd class="col-7 mb-0">
                @if(item.markupValue() != null)
                    @template.codex.fragments.richText(content = item.markupValue())
                @elseif(item.href() != null)
                    <a href="${item.href()}" target="_blank" rel="noopener noreferrer" class="text-break">
                        <i class="bi bi-box-arrow-up-right me-1" aria-hidden="true"></i>${item.plainValue()}<span
                            class="visually-hidden"> (opens in a new tab)</span>
                    </a>
                @else
                    ${item.plainValue()}
                @endif
            </dd>
        @endfor
    </dl>
</div>
