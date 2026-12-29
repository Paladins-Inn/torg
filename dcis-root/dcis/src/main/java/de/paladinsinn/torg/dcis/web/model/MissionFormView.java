/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The form to create or edit a mission.
 *
 * @param frame              the layout data.
 * @param create             whether a mission is created.
 * @param action             the target of the form.
 * @param cancelUrl          where cancel leads to.
 * @param id                 the id of the mission; {@code null} when creating.
 * @param shownPublished     whether the mission was published when the form was opened, sent back hidden.
 * @param shownFactions      the factions that were assigned when the form was opened, sent back hidden.
 * @param name               the name.
 * @param description        the description.
 * @param start              the start as value of a date field ({@code yyyy-MM-dd}).
 * @param period             the fields of the period picker.
 * @param published          whether the mission is published.
 * @param driveThruUrl       the DriveThruRPG URL.
 * @param successCriteria    the criteria of a success.
 * @param goodSuccessCriteria the criteria of a good success.
 * @param outstandingSuccessCriteria the criteria of an outstanding success.
 * @param canAssignFactions  whether the user may choose the factions.
 * @param factions           the factions to choose from, the assigned ones selected.
 * @param historyEntry       the text of the history entry.
 * @param historyUrl         the history fragment; {@code null} when creating.
 * @param errors             the localised errors.
 * @param imageUrl           the URL of the title image for the URL input; {@code null} for none.
 * @param imageSrc           the preview of the stored title image as the browser loads it; {@code null} for none.
 * @param ced                the Core Earth Date (CED) as {@code yyyy-MM-dd} (ADR-062).
 */
public record MissionFormView(
        Frame frame,
        boolean create,
        String action,
        String cancelUrl,
        String id,
        boolean shownPublished,
        List<String> shownFactions,
        String name,
        String description,
        String start,
        PeriodPicker period,
        boolean published,
        String driveThruUrl,
        String successCriteria,
        String goodSuccessCriteria,
        String outstandingSuccessCriteria,
        boolean canAssignFactions,
        List<Option> factions,
        String historyEntry,
        String historyUrl,
        List<String> errors,
        String imageUrl,
        String imageSrc,
        String ced
) {
    /**
     * The period picker of the mission form: months, weeks, and days, and the end of the mission (ADR-044).
     *
     * @param months the months as field value.
     * @param weeks  the weeks as field value.
     * @param days   the days as field value.
     * @param endsOn the text of the end of the mission for the start and period of the form, for example "The mission
     *               ends on 8 Jan 2027 at 00:00."; the text of an unknown end if start or period is missing.
     * @param monthsError the error text of the months field of a refused form; {@code null} if it is valid. The same
     *                    for {@code weeksError} and {@code daysError} (A11Y-16).
     * @param weeksError  the error text of the weeks field; {@code null} if it is valid.
     * @param daysError   the error text of the days field; {@code null} if it is valid.
     * @param periodError the error text of the period as a whole, for example a sum of zero; {@code null} if valid.
     */
    public record PeriodPicker(String months, String weeks, String days, String endsOn, String monthsError,
                               String weeksError, String daysError, String periodError) {
        /** The id of the months field; the error of the period as a whole links to it, the first field. */
        public static final String MONTHS_ID = "f-period-months";
        /** The id of the weeks field. */
        public static final String WEEKS_ID = "f-period-weeks";
        /** The id of the days field. */
        public static final String DAYS_ID = "f-period-days";

        /**
         * @param prefix the start of the messages of the error summary, for example "Period: ".
         * @return the messages of the error summary that belong to the fields of the picker, mapped to the id of the
         *         field (A11Y-16); the error of the period as a whole belongs to the months field.
         */
        public Map<String, String> errorFields(final String prefix) {
            Map<String, String> fields = new LinkedHashMap<>();
            put(fields, prefix, monthsError, MONTHS_ID);
            put(fields, prefix, weeksError, WEEKS_ID);
            put(fields, prefix, daysError, DAYS_ID);
            put(fields, prefix, periodError, MONTHS_ID);
            return fields;
        }

        /**
         * @param field the field: {@code months}, {@code weeks}, or {@code days}.
         * @return the ids of the error texts that describe the field: its own error and the error of the period as a
         *         whole, separated by a space; {@code null} if there is none.
         */
        public String errorIds(final String field) {
            String own = switch (field) {
                case "months" -> monthsError == null ? null : MONTHS_ID + "-error";
                case "weeks" -> weeksError == null ? null : WEEKS_ID + "-error";
                default -> daysError == null ? null : DAYS_ID + "-error";
            };
            String whole = periodError == null ? null : "f-period-error";
            if (own == null) {
                return whole;
            }
            return whole == null ? own : own + " " + whole;
        }

        private static void put(final Map<String, String> fields, final String prefix, final String error,
                                final String id) {
            if (error != null) {
                fields.putIfAbsent(prefix + error, id);
            }
        }
    }
}
