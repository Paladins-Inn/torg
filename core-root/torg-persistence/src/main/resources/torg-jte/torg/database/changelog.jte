<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The database changes that Liquibase applied (ADR-004), shared by the applications: a table, the last change first,
     or a note if there is no table of Liquibase. The page of the application decides who may see it.

     changelog  the model, built with ChangelogView.of(appliedChangesets.findAll(), userTime::dateTime).
     text       the UI texts by key, for example ChangelogTexts.forLocale(locale). --%>
@param de.paladinsinn.torg.core.persistence.changelog.ChangelogView changelog
@param java.util.function.Function<String, String> text

<div class="card border-0 shadow-sm torg-database-changelog">
    @if(changelog.rows().isEmpty())
        <div class="card-body">
            <p class="text-body-secondary mb-0">${text.apply(changelog.available() ? "database-changelog.empty" : "database-changelog.unavailable")}</p>
        </div>
    @else
        <div class="table-responsive" role="region" tabindex="0" aria-label="${text.apply("database-changelog.title")}">
            <table class="table table-hover align-middle mb-0">
                <caption class="visually-hidden">${text.apply("database-changelog.title")}</caption>
                <thead>
                <tr>
                    <th scope="col" class="text-end">${text.apply("database-changelog.order")}</th>
                    <th scope="col">${text.apply("database-changelog.executed")}</th>
                    <th scope="col">${text.apply("database-changelog.changeset")}</th>
                    <th scope="col">${text.apply("database-changelog.version")}</th>
                    <th scope="col">${text.apply("database-changelog.tag")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : changelog.rows())
                    <tr>
                        <td class="text-end">${row.order()}</td>
                        <td class="text-nowrap"><time datetime="${row.timestamp()}">${row.executed()}</time></td>
                        <th scope="row" class="fw-normal text-break">${row.changeset()}</th>
                        <td>${row.version()}</td>
                        <td>${row.tag()}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
</div>
