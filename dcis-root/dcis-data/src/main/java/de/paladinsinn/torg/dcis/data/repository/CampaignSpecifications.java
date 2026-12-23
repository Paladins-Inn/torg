/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.data.model.Briefing;
import de.paladinsinn.torg.dcis.data.model.Debrief;
import de.paladinsinn.torg.dcis.data.model.Mission;
import de.paladinsinn.torg.dcis.data.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.data.model.Operative;
import de.paladinsinn.torg.dcis.data.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import jakarta.persistence.criteria.AbstractQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Builds the searches of missions, briefings, debriefs, reports, and notes to operatives. The faction (tenant) is
 * always applied where a method takes it (ADR-043). A viewer restricts the result to what the viewer may see; the
 * restriction mirrors the visibility rules of the application (BriefingVisibility, ReportVisibility).
 */
public final class CampaignSpecifications {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private CampaignSpecifications() {
    }

    /**
     * @param faction       the faction (tenant) slug the missions are assigned to.
     * @param filter        the search criteria.
     * @param publishedOnly {@code true} to return published missions only.
     * @return the specification.
     */
    public static Specification<Mission> missions(
            final String faction, final MissionFilter filter, final boolean publishedOnly) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.isMember(faction, root.<java.util.Set<String>>get("factions")));
            text(predicates, builder, root.get("name"), filter.text());
            active(predicates, builder, root, filter.includeDeleted());
            if (publishedOnly) {
                predicates.add(builder.isTrue(root.get("published")));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * @param faction the faction (tenant) slug of the briefings.
     * @param filter  the search criteria.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @return the specification.
     */
    public static Specification<Briefing> briefings(
            final String faction, final BriefingFilter filter, final UUID viewer) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("faction"), faction));
            if (filter.mission() != null) {
                predicates.add(builder.equal(root.get("mission"), filter.mission()));
            }
            if (filter.commander() != null) {
                predicates.add(builder.equal(root.get("commander"), filter.commander()));
            }
            range(predicates, builder, root.get("date"), filter.from(), filter.to());
            activeOrCommanded(predicates, builder, root, filter.includeDeleted(), viewer);
            briefingViewer(predicates, query, builder, root, viewer);
            if (filter.openPlacesOnly()) {
                openPlaces(predicates, query, builder, root);
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * The briefings of {@link #briefings(String, BriefingFilter, UUID)} without a viewer, restricted to the briefings
     * of published missions that are not deleted: the briefings anybody may see, for the bulletin board.
     *
     * @param faction the faction (tenant) slug of the briefings.
     * @param filter  the search criteria.
     * @return the specification.
     */
    public static Specification<Briefing> briefingsOfPublishedMissions(
            final String faction, final BriefingFilter filter) {
        Specification<Briefing> published = (root, query, builder) -> {
            Subquery<UUID> mission = query.subquery(UUID.class);
            Root<Mission> found = mission.from(Mission.class);
            mission.select(found.get("id")).where(
                    builder.equal(found.get("id"), root.get("mission")),
                    builder.isTrue(found.get("published")),
                    builder.isNull(found.get("deleted")));
            return builder.exists(mission);
        };
        return briefings(faction, filter, null).and(published);
    }

    /**
     * @param operative      the id of the operative registered for the briefings.
     * @param includeDeleted whether deleted briefings are returned too.
     * @param viewer         the user profile the result is restricted to; {@code null} for no restriction.
     * @return the specification.
     */
    public static Specification<Briefing> briefingsOf(
            final UUID operative, final boolean includeDeleted, final UUID viewer) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            Subquery<UUID> registered = query.subquery(UUID.class);
            Root<Briefing> briefing = registered.from(Briefing.class);
            Join<Object, Object> team = briefing.join("team");
            registered.select(briefing.get("id")).where(
                    builder.equal(briefing.get("id"), root.get("id")),
                    builder.equal(team.get("operative"), operative));
            predicates.add(builder.exists(registered));
            activeOrCommanded(predicates, builder, root, includeDeleted, viewer);
            briefingViewer(predicates, query, builder, root, viewer);
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * @param mission the id of the mission.
     * @param faction the faction (tenant) slug of the briefings.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @return the specification of the active briefings of the mission.
     */
    public static Specification<Briefing> briefingsOfMission(
            final UUID mission, final String faction, final UUID viewer) {
        return briefings(faction, BriefingFilter.ofMission(mission), viewer);
    }

    /**
     * @param faction the faction (tenant) slug of the briefings of the debriefs.
     * @param filter  the search criteria.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @return the specification.
     */
    public static Specification<Debrief> debriefs(
            final String faction, final DebriefFilter filter, final UUID viewer) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            Subquery<UUID> scope = query.subquery(UUID.class);
            Root<Briefing> briefing = scope.from(Briefing.class);
            List<Predicate> scoped = new ArrayList<>();
            scoped.add(builder.equal(briefing.get("id"), root.get("briefing")));
            scoped.add(builder.equal(briefing.get("faction"), faction));
            if (filter.mission() != null) {
                scoped.add(builder.equal(briefing.get("mission"), filter.mission()));
            }
            scope.select(briefing.get("id")).where(scoped.toArray(Predicate[]::new));
            predicates.add(builder.exists(scope));
            if (viewer == null) {
                active(predicates, builder, root, filter.includeDeleted());
            } else {
                Subquery<UUID> commanded = query.subquery(UUID.class);
                Root<Briefing> own = commanded.from(Briefing.class);
                commanded.select(own.get("id")).where(
                        builder.equal(own.get("id"), root.get("briefing")),
                        builder.equal(own.get("commander"), viewer));
                // A commander lists the deleted debriefs of the own briefings only (exception of ADR-007).
                predicates.add(filter.includeDeleted()
                        ? builder.or(builder.isNull(root.get("deleted")), builder.exists(commanded))
                        : builder.isNull(root.get("deleted")));

                Subquery<UUID> confirmed = query.subquery(UUID.class);
                Root<Briefing> played = confirmed.from(Briefing.class);
                Join<Object, Object> team = played.join("team");
                Root<Operative> operative = confirmed.from(Operative.class);
                confirmed.select(played.get("id")).where(
                        builder.equal(played.get("id"), root.get("briefing")),
                        builder.equal(team.get("status"), ParticipationStatus.CONFIRMED),
                        builder.equal(operative.get("id"), team.get("operative")),
                        builder.equal(operative.get("owner"), viewer));

                predicates.add(builder.or(builder.exists(commanded), builder.exists(confirmed)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * @param faction the faction (tenant) slug of the reports.
     * @param filter  the search criteria.
     * @param viewer  the user profile the result is restricted to; {@code null} for no restriction.
     * @return the specification.
     */
    public static Specification<Report> reports(final String faction, final ReportFilter filter, final UUID viewer) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("faction"), faction));
            if (filter.commander() != null) {
                predicates.add(builder.equal(root.get("commander"), filter.commander()));
            }
            range(predicates, builder, root.get("date"), filter.from(), filter.to());
            activeOrCommanded(predicates, builder, root, filter.includeDeleted(), viewer);
            reportViewer(predicates, query, builder, root, viewer);
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * @param operative      the id of the operative registered for the reports.
     * @param includeDeleted whether deleted reports are returned too.
     * @param viewer         the user profile the result is restricted to; {@code null} for no restriction.
     * @return the specification.
     */
    public static Specification<Report> reportsOf(
            final UUID operative, final boolean includeDeleted, final UUID viewer) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            Subquery<UUID> registered = query.subquery(UUID.class);
            Root<Report> report = registered.from(Report.class);
            Join<Object, Object> team = report.join("team");
            registered.select(report.get("id")).where(
                    builder.equal(report.get("id"), root.get("id")),
                    builder.equal(team.get("operative"), operative));
            predicates.add(builder.exists(registered));
            activeOrCommanded(predicates, builder, root, includeDeleted, viewer);
            reportViewer(predicates, query, builder, root, viewer);
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * @param note           the id of the note to operatives the reports answer.
     * @param includeDeleted whether deleted reports are returned too.
     * @param viewer         the user profile the result is restricted to; {@code null} for no restriction.
     * @return the specification.
     */
    public static Specification<Report> reportsOfNote(
            final UUID note, final boolean includeDeleted, final UUID viewer) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("note"), note));
            activeOrCommanded(predicates, builder, root, includeDeleted, viewer);
            reportViewer(predicates, query, builder, root, viewer);
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * @param faction         the faction (tenant) slug the notes are assigned to.
     * @param filter          the search criteria.
     * @param publishedBefore only notes published at or before this time; {@code null} for no restriction.
     * @return the specification.
     */
    public static Specification<NoteToOperatives> notes(
            final String faction, final NoteToOperativesFilter filter, final OffsetDateTime publishedBefore) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.isMember(faction, root.<java.util.Set<String>>get("factions")));
            text(predicates, builder, root.get("name"), filter.text());
            active(predicates, builder, root, filter.includeDeleted());
            if (publishedBefore != null) {
                predicates.add(builder.lessThanOrEqualTo(root.get("publishDate"), publishedBefore));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    // ---- shared parts ----

    /**
     * The briefings with open places: the operatives sought minus the reserved places exceed the confirmed
     * registrations, which a correlated subquery counts.
     */
    private static void openPlaces(final List<Predicate> predicates, final AbstractQuery<?> query,
                                   final CriteriaBuilder builder, final Root<Briefing> root) {
        Subquery<Long> confirmed = query.subquery(Long.class);
        Root<Briefing> briefing = confirmed.from(Briefing.class);
        Join<Object, Object> team = briefing.join("team");
        confirmed.select(builder.count(team.get("operative"))).where(
                builder.equal(briefing.get("id"), root.get("id")),
                builder.equal(team.get("status"), ParticipationStatus.CONFIRMED));
        Expression<Integer> places = builder.diff(root.<Integer>get("maxOperatives"),
                root.<Integer>get("reservedPlaces"));
        predicates.add(builder.greaterThan(places.as(Long.class), confirmed));
    }

    /**
     * The commander, the briefings of published missions, and the briefings that an operative of the viewer is
     * registered for; a declined registration grants nothing.
     */
    private static void briefingViewer(final List<Predicate> predicates, final AbstractQuery<?> query,
                                       final CriteriaBuilder builder, final Root<Briefing> root, final UUID viewer) {
        if (viewer == null) {
            return;
        }
        Subquery<UUID> published = query.subquery(UUID.class);
        Root<Mission> mission = published.from(Mission.class);
        published.select(mission.get("id")).where(
                builder.equal(mission.get("id"), root.get("mission")),
                builder.isTrue(mission.get("published")));

        Subquery<UUID> handled = query.subquery(UUID.class);
        Root<Briefing> briefing = handled.from(Briefing.class);
        Join<Object, Object> team = briefing.join("team");
        Root<Operative> operative = handled.from(Operative.class);
        handled.select(briefing.get("id")).where(
                builder.equal(briefing.get("id"), root.get("id")),
                builder.notEqual(team.get("status"), ParticipationStatus.DECLINED),
                builder.equal(operative.get("id"), team.get("operative")),
                builder.equal(operative.get("owner"), viewer));

        predicates.add(builder.or(builder.equal(root.get("commander"), viewer), builder.exists(published),
                builder.exists(handled)));
    }

    /** The commander and the reports that an operative of the viewer has a confirmed registration for. */
    private static void reportViewer(final List<Predicate> predicates, final AbstractQuery<?> query,
                                     final CriteriaBuilder builder, final Root<Report> root, final UUID viewer) {
        if (viewer == null) {
            return;
        }
        Subquery<UUID> handled = query.subquery(UUID.class);
        Root<Report> report = handled.from(Report.class);
        Join<Object, Object> team = report.join("team");
        Root<Operative> operative = handled.from(Operative.class);
        handled.select(report.get("id")).where(
                builder.equal(report.get("id"), root.get("id")),
                builder.equal(team.get("status"), ParticipationStatus.CONFIRMED),
                builder.equal(operative.get("id"), team.get("operative")),
                builder.equal(operative.get("owner"), viewer));
        predicates.add(builder.or(builder.equal(root.get("commander"), viewer), builder.exists(handled)));
    }

    /**
     * Without a viewer, {@link #active}. With a viewer, the deleted entries only of the viewer as commander (exception
     * of ADR-007 for commanders).
     */
    private static void activeOrCommanded(final List<Predicate> predicates, final CriteriaBuilder builder,
                                          final Root<?> root, final boolean includeDeleted, final UUID viewer) {
        if (viewer == null || !includeDeleted) {
            active(predicates, builder, root, includeDeleted);
        } else {
            predicates.add(builder.or(builder.isNull(root.get("deleted")), builder.equal(root.get("commander"), viewer)));
        }
    }

    private static void active(final List<Predicate> predicates, final CriteriaBuilder builder, final Root<?> root,
                               final boolean includeDeleted) {
        if (!includeDeleted) {
            predicates.add(builder.isNull(root.get("deleted")));
        }
    }

    private static void range(final List<Predicate> predicates, final CriteriaBuilder builder,
                              final Path<OffsetDateTime> date, final OffsetDateTime from, final OffsetDateTime to) {
        if (from != null) {
            predicates.add(builder.greaterThanOrEqualTo(date, from));
        }
        if (to != null) {
            predicates.add(builder.lessThan(date, to));
        }
    }

    private static void text(final List<Predicate> predicates, final CriteriaBuilder builder,
                             final Expression<String> name, final String text) {
        if (text != null && !text.isBlank()) {
            String pattern = "%" + text.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            predicates.add(builder.like(builder.lower(name), pattern, '\\'));
        }
    }
}
