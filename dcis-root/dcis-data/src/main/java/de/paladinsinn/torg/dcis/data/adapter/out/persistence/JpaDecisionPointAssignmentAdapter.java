/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointAssignmentPort;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointScope;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.model.DcisEntity;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * JPA implementation of the {@link DecisionPointAssignmentPort}: the computed assignment of a decision point and its
 * evaluation (ADR-062). The queries are native SQL, because the end of a mission or a note to operatives is its start
 * plus its ISO 8601 period, which PostgreSQL computes as an interval in UTC. The lists read the ids of a page in SQL and
 * load the entities by id, so the entities keep their mapping (element collections, formulas).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaDecisionPointAssignmentAdapter implements DecisionPointAssignmentPort {
    /** The end of a mission: start plus period, computed in UTC. */
    private static final String MISSION_END =
            "((m.start_date AT TIME ZONE 'UTC') + CAST(m.period AS interval)) AT TIME ZONE 'UTC'";
    /** The end of a note to operatives: start plus period, computed in UTC. */
    private static final String NOTE_END =
            "((n.start_date AT TIME ZONE 'UTC') + CAST(n.period AS interval)) AT TIME ZONE 'UTC'";
    /** The assigned missions, published or not (alias {@code m}). */
    private static final String MISSIONS_SQL = " FROM dcis_mission m WHERE m.deleted IS NULL AND " + MISSION_END
            + " BETWEEN :from AND :to AND EXISTS (SELECT 1 FROM dcis_mission_faction mf WHERE mf.mission_id = m.id"
            + " AND mf.faction_slug IN (:factions))";
    /** The assigned reports (alias {@code r}). */
    private static final String REPORTS_SQL = " FROM dcis_report r WHERE r.deleted IS NULL"
            + " AND r.report_date BETWEEN :from AND :to AND r.faction_slug IN (:factions)";
    /** The assigned notes to operatives (alias {@code n}). */
    private static final String NOTES_SQL = " FROM dcis_note_to_operatives n WHERE n.deleted IS NULL AND " + NOTE_END
            + " BETWEEN :from AND :to AND EXISTS (SELECT 1 FROM dcis_note_to_operatives_faction nf"
            + " WHERE nf.note_id = n.id AND nf.faction_slug IN (:factions))";
    /** The assigned missions and their debriefs: active debriefs of active briefings of a faction of the scope. */
    private static final String DEBRIEFS = "WITH assigned AS (SELECT m.id, m.name" + MISSIONS_SQL + "),"
            + " debriefs AS (SELECT d.id, d.success, b.id AS briefing, b.mission_id, a.name, b.faction_slug,"
            + " b.session_date, d.ced FROM dcis_debrief d JOIN dcis_briefing b ON b.id = d.briefing_id"
            + " JOIN assigned a ON a.id = b.mission_id WHERE d.deleted IS NULL AND b.deleted IS NULL"
            + " AND b.faction_slug IN (:factions))";
    /** The rows of the debriefs and reports of the scope. */
    private static final String ROWS = DEBRIEFS + ", outcome_rows AS ("
            + "SELECT 'MISSION' AS source, d.id, d.mission_id AS target, d.briefing, d.name, d.faction_slug AS faction,"
            + " d.session_date AS row_date, d.success AS outcome, d.ced FROM debriefs d"
            + " UNION ALL SELECT 'REPORT', r.id, r.id, CAST(NULL AS uuid), r.name, r.faction_slug, r.report_date,"
            + " r.success, r.ced" + REPORTS_SQL + ")";
    private static final String ROW_COLUMNS = "source, id, target, briefing, name, faction, row_date, outcome, ced";
    /** The number of the columns of the operative, its success level included, before the columns of its row. */
    private static final int OPERATIVE_COLUMNS = 4;

    @NonNull
    private final EntityManager entityManager;
    @NonNull
    private final MissionRepository missions;
    @NonNull
    private final MissionEntityMapper missionMapper;
    @NonNull
    private final ReportRepository reports;
    @NonNull
    private final ReportEntityMapper reportMapper;
    @NonNull
    private final NoteToOperativesRepository notes;
    @NonNull
    private final NoteToOperativesEntityMapper noteMapper;

    @Override
    public Page<Mission> missions(final DecisionPointScope scope, final boolean publishedOnly,
                                  final PageRequest request) {
        String where = MISSIONS_SQL + (publishedOnly ? " AND m.published" : "");
        return byIds(scope, where, "m", "m.ced DESC NULLS LAST, m.start_date DESC, m.name, m.id", request, missions, missionMapper::toDomain);
    }

    @Override
    public Page<Report> reports(final DecisionPointScope scope, final PageRequest request) {
        return byIds(scope, REPORTS_SQL, "r", "r.ced DESC NULLS LAST, r.report_date DESC, r.name, r.id", request, reports,
                reportMapper::toDomain);
    }

    @Override
    public Page<NoteToOperatives> notes(final DecisionPointScope scope, final PageRequest request) {
        return byIds(scope, NOTES_SQL, "n", "n.ced DESC NULLS LAST, n.start_date DESC, n.name, n.id", request, notes, noteMapper::toDomain);
    }

    @Override
    public DecisionPointEvaluation evaluation(final DecisionPointScope scope) {
        Map<OutcomeLevel, Long> debriefs = new EnumMap<>(OutcomeLevel.class);
        for (Object[] row : rows(query(DEBRIEFS + " SELECT success, count(*) FROM debriefs GROUP BY success", scope))) {
            debriefs.put(OutcomeLevel.valueOf((String) row[0]), number(row[1]));
        }
        long withoutResult = number(query(DEBRIEFS + " SELECT count(*) FROM assigned a"
                + " WHERE NOT EXISTS (SELECT 1 FROM debriefs d WHERE d.mission_id = a.id)", scope).getSingleResult());
        Map<OutcomeLevel, Long> reported = new EnumMap<>(OutcomeLevel.class);
        for (Object[] row : rows(query("SELECT r.success, count(*)" + REPORTS_SQL + " GROUP BY r.success", scope))) {
            reported.put(OutcomeLevel.valueOf((String) row[0]), number(row[1]));
        }
        log.debug("Evaluated the scope of a decision point. debriefs={}, withoutResult={}, reports={}",
                debriefs, withoutResult, reported);
        return new DecisionPointEvaluation(debriefs, withoutResult, reported);
    }

    @Override
    public Page<OutcomeRow> outcomes(final DecisionPointScope scope, final OutcomeFilter filter,
                                     final PageRequest request) {
        String filtered = ROWS + ", filtered_rows AS (SELECT * FROM outcome_rows" + where(filter, true) + ")";
        long total = number(filtered(filtered + " SELECT count(*) FROM filtered_rows", scope, filter)
                .getSingleResult());
        Query page = filtered(filtered + " SELECT " + ROW_COLUMNS + " FROM filtered_rows"
                + " ORDER BY ced DESC NULLS LAST, row_date DESC, source, id", scope, filter);
        List<OutcomeRow> content = rows(paged(page, request)).stream().map(row -> row(row, 0)).toList();
        return new Page<>(content, request.page(), request.size(), total);
    }

    @Override
    public Page<OutcomeOperative> operatives(final DecisionPointScope scope, final OutcomeFilter filter,
                                             final PageRequest request) {
        // The source and the target filter the rows; the outcome filters the success level of the operative (F28).
        String members = ROWS + ", filtered_rows AS (SELECT * FROM outcome_rows" + where(filter, false) + "),"
                + " members AS (SELECT od.operative_id AS operative, od.success AS member_success, f."
                + ROW_COLUMNS.replace(", ", ", f.")
                + " FROM filtered_rows f JOIN dcis_operative_debrief od ON f.source = 'MISSION' AND od.debrief_id = f.id"
                + " UNION ALL SELECT rp.operative_id, rp.success, f." + ROW_COLUMNS.replace(", ", ", f.")
                + " FROM filtered_rows f JOIN dcis_report_participant rp ON f.source = 'REPORT'"
                + " AND rp.report_id = f.id AND rp.status = 'CONFIRMED')";
        String memberWhere = filter.outcome() != null ? " WHERE mb.member_success = :outcome" : "";
        long total = number(filtered(members + " SELECT count(*) FROM members mb"
                + " JOIN dcis_operative o ON o.id = mb.operative" + memberWhere, scope, filter).getSingleResult());
        Query page = filtered(members + " SELECT o.id AS operative_id, o.name AS operative_name, o.faction_slug,"
                + " mb.member_success, mb." + ROW_COLUMNS.replace(", ", ", mb.")
                + " FROM members mb JOIN dcis_operative o ON o.id = mb.operative" + memberWhere
                + " ORDER BY mb.ced DESC NULLS LAST, mb.row_date DESC, o.name, o.id, mb.id", scope, filter);
        List<OutcomeOperative> content = rows(paged(page, request)).stream()
                .map(row -> new OutcomeOperative((UUID) row[0], (String) row[1], (String) row[2],
                        outcome(row[OPERATIVE_COLUMNS - 1]),
                        row(row, OPERATIVE_COLUMNS)))
                .toList();
        return new Page<>(content, request.page(), request.size(), total);
    }

    /** Pages the ids of a native query and loads the entities by id, in the order of the ids. */
    private <E extends DcisEntity, D> Page<D> byIds(
            final DecisionPointScope scope, final String where, final String alias, final String order,
            final PageRequest request, final JpaRepository<E, UUID> repository, final Function<E, D> mapper) {
        long total = number(query("SELECT count(*)" + where, scope).getSingleResult());
        List<UUID> ids = paged(query("SELECT " + alias + ".id" + where + " ORDER BY " + order, scope), request)
                .getResultList().stream().map(UUID.class::cast).toList();
        Map<UUID, E> found = new LinkedHashMap<>();
        repository.findAllById(ids).forEach(entity -> found.putIfAbsent(entity.getId(), entity));
        List<D> content = ids.stream().map(found::get).filter(Objects::nonNull).map(mapper).toList();
        return new Page<>(content, request.page(), request.size(), total);
    }

    private Query query(final String sql, final DecisionPointScope scope) {
        return entityManager.createNativeQuery(sql)
                .setParameter("from", scope.from())
                .setParameter("to", scope.to())
                .setParameter("factions", List.copyOf(scope.factions()));
    }

    private Query filtered(final String sql, final DecisionPointScope scope, final OutcomeFilter filter) {
        Query result = query(sql, scope);
        if (filter.source() != null) {
            result.setParameter("source", filter.source().name());
        }
        if (filter.outcome() != null) {
            result.setParameter("outcome", filter.outcome().name());
        }
        if (filter.target() != null) {
            result.setParameter("target", filter.target());
        }
        return result;
    }

    /**
     * @param filter      the filters.
     * @param withOutcome {@code true} to filter the rows by their outcome; {@code false} for the operatives, whose own
     *                    success level the outcome filters (F28).
     * @return the condition of the rows.
     */
    private static String where(final OutcomeFilter filter, final boolean withOutcome) {
        StringBuilder result = new StringBuilder(" WHERE 1 = 1");
        if (filter.source() != null) {
            result.append(" AND source = :source");
        }
        if (withOutcome && filter.outcome() != null) {
            result.append(" AND outcome = :outcome");
        }
        if (filter.target() != null) {
            result.append(" AND target = :target");
        }
        return result.toString();
    }

    private static Query paged(final Query query, final PageRequest request) {
        return query.setFirstResult(request.page() * request.size()).setMaxResults(request.size());
    }

    @SuppressWarnings("unchecked")
    private static List<Object[]> rows(final Query query) {
        return (List<Object[]>) query.getResultList();
    }

    /** The row of the debrief or report in the columns of {@link #ROW_COLUMNS}, starting at {@code offset}. */
    private static OutcomeRow row(final Object[] row, final int offset) {
        int column = offset;
        OutcomeSource source = OutcomeSource.valueOf((String) row[column++]);
        UUID id = (UUID) row[column++];
        UUID target = (UUID) row[column++];
        UUID briefing = (UUID) row[column++];
        String name = (String) row[column++];
        String faction = (String) row[column++];
        OffsetDateTime date = time(row[column++]);
        return new OutcomeRow(source, id, target, briefing, name, faction, date,
                OutcomeLevel.valueOf((String) row[column]), day(row[column + 1]));
    }

    /** A date column; the driver gives a {@link Date}, Hibernate a {@link LocalDate}. */
    static LocalDate day(final Object value) {
        return value instanceof Date date ? date.toLocalDate() : (LocalDate) value;
    }

    /**
     * @param value the success level of an operative as stored; {@code null} while the commander has not written it.
     * @return the outcome, or {@code null}.
     */
    static OutcomeLevel outcome(final Object value) {
        return value == null ? null : OutcomeLevel.valueOf((String) value);
    }

    private static long number(final Object value) {
        return ((Number) value).longValue();
    }

    /**
     * @param value a {@code timestamp with time zone} as the JDBC driver returns it in a native query.
     * @return the time in UTC.
     */
    static OffsetDateTime time(final Object value) {
        return switch (value) {
            case OffsetDateTime time -> time.withOffsetSameInstant(ZoneOffset.UTC);
            case Instant instant -> instant.atOffset(ZoneOffset.UTC);
            case Timestamp timestamp -> timestamp.toInstant().atOffset(ZoneOffset.UTC);
            default -> throw new IllegalStateException("Unexpected type of a time: " + value.getClass().getName());
        };
    }
}
