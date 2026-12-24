<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The evaluation of a decision point (ADR-062, to-do 53 D8 and D9): two pie charts as server-generated SVG, each with
     a table of its values and its total beside it. The SVG is built and escaped by the PieChart of the web layer; it
     holds no user markup. The missions without result are a row of the table and no slice of the chart. --%>
@param de.paladinsinn.torg.dcis.web.model.EvaluationView view
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<div class="row g-4">
    <section class="col-12 col-xl-6" aria-labelledby="dcis-evaluation-debriefs">
        <h3 class="h6" id="dcis-evaluation-debriefs">${t.text("decision-point.evaluation.debriefs")}</h3>
        <div class="d-flex flex-wrap gap-3 align-items-start">
            <figure class="dcis-pie-figure mb-0">$unsafe{view.debriefChart()}</figure>
            <table class="table table-sm dcis-evaluation-table w-auto" data-chart="debriefs">
                <caption class="visually-hidden">${t.text("decision-point.evaluation.debriefs")}</caption>
                <thead><tr>
                    <th scope="col">${t.text("decision-point.column.outcome")}</th>
                    <th scope="col" class="text-end">${t.text("decision-point.column.count")}</th>
                    <th scope="col" class="text-end">${t.text("decision-point.column.percent")}</th>
                </tr></thead>
                <tbody>
                    @for(var row : view.debriefRows())
                        <tr data-key="${row.key()}">
                            <th scope="row">${row.label()}</th>
                            <td class="text-end">${row.count()}</td>
                            <td class="text-end">${row.percent() != null ? row.percent() : t.text("decision-point.evaluation.no-slice")}</td>
                        </tr>
                    @endfor
                </tbody>
                <tfoot><tr data-key="total">
                    <th scope="row">${t.text("decision-point.evaluation.total")}</th>
                    <td class="text-end">${view.missionTotal()}</td>
                    <td></td>
                </tr></tfoot>
            </table>
        </div>
    </section>
    <section class="col-12 col-xl-6" aria-labelledby="dcis-evaluation-reports">
        <h3 class="h6" id="dcis-evaluation-reports">${t.text("decision-point.evaluation.reports")}</h3>
        <div class="d-flex flex-wrap gap-3 align-items-start">
            <figure class="dcis-pie-figure mb-0">$unsafe{view.reportChart()}</figure>
            <table class="table table-sm dcis-evaluation-table w-auto" data-chart="reports">
                <caption class="visually-hidden">${t.text("decision-point.evaluation.reports")}</caption>
                <thead><tr>
                    <th scope="col">${t.text("decision-point.column.outcome")}</th>
                    <th scope="col" class="text-end">${t.text("decision-point.column.count")}</th>
                    <th scope="col" class="text-end">${t.text("decision-point.column.percent")}</th>
                </tr></thead>
                <tbody>
                    @for(var row : view.reportRows())
                        <tr data-key="${row.key()}">
                            <th scope="row">${row.label()}</th>
                            <td class="text-end">${row.count()}</td>
                            <td class="text-end">${row.percent()}</td>
                        </tr>
                    @endfor
                </tbody>
                <tfoot><tr data-key="total">
                    <th scope="row">${t.text("decision-point.evaluation.total")}</th>
                    <td class="text-end">${view.reportTotal()}</td>
                    <td></td>
                </tr></tfoot>
            </table>
        </div>
    </section>
</div>
