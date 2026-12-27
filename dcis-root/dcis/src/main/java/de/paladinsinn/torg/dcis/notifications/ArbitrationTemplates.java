/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;

/**
 * The ids of the message templates of the arbitrations and their typed parameters (ADR-055). Each template
 * {@code <id>.jte} lives in {@code src/main/jte-notifications} and declares one of these records as {@code model}.
 * The models carry no personal data of the recipient.
 *
 * @author klenkes74
 * @since 2.2.0
 */
public final class ArbitrationTemplates {
    /** The template for the parties of a new arbitration. */
    public static final String CREATED = "arbitration-created";
    /** The template for a judge who was assigned to an arbitration. */
    public static final String JUDGE_ASSIGNED = "arbitration-judge-assigned";
    /** The template for the admins when no judge is free. */
    public static final String WITHOUT_JUDGE = "arbitration-without-judge";
    /** The template for the parties of a concluded arbitration. */
    public static final String CONCLUDED = "arbitration-concluded";

    /** The template for the claimants, the respondents, and the judge of a deleted arbitration. */
    public static final String DELETED = "arbitration-deleted";
    /** The role of the preceding judge in {@link Concluded#role()} and {@link Deleted#role()}. */
    public static final String ROLE_JUDGE = "judge";

    private ArbitrationTemplates() {
    }

    /**
     * @param name the name of the arbitration.
     * @param role the role of the recipient in the arbitration, as the suffix of {@code arbitration.role.<role>}.
     * @param link the link to the arbitration; {@code null} without a base URL.
     */
    public record Created(String name, String role, NotificationLink link) implements TemplateModel {
    }

    /**
     * @param name      the name of the arbitration.
     * @param automatic whether the automatic assignment chose the judge.
     * @param link      the link to the arbitration; {@code null} without a base URL.
     */
    public record JudgeAssigned(String name, boolean automatic, NotificationLink link) implements TemplateModel {
    }

    /**
     * @param name the name of the arbitration.
     * @param link the link to the arbitration; {@code null} without a base URL.
     */
    public record WithoutJudge(String name, NotificationLink link) implements TemplateModel {
    }

    /**
     * @param name the name of the arbitration.
     * @param role the role of the recipient in the arbitration, as the suffix of {@code arbitration.role.<role>}, or
     *             {@link #ROLE_JUDGE} for the preceding judge.
     * @param link the link to the arbitration; {@code null} without a base URL.
     */
    public record Concluded(String name, String role, NotificationLink link) implements TemplateModel {
    }

    /**
     * The model has no link: a deleted arbitration is not reachable.
     *
     * @param name the name of the arbitration.
     * @param role the role of the recipient in the arbitration, as the suffix of {@code arbitration.role.<role>}, or
     *             {@link #ROLE_JUDGE} for the preceding judge.
     */
    public record Deleted(String name, String role) implements TemplateModel {
    }
}
