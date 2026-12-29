/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The shared display of a history (ADR-053, ADR-066): the view models of the fragments {@code torg/history/history.jte} and
 * {@code torg/history/changes.jte}, their texts from the bundles {@code i18n/torg-history}, and the stylesheet
 * {@code /torg/css/history.css}. The display knows neither the source of its rows nor a right: the application gives it only
 * what the reader may see.
 */
package de.paladinsinn.torg.core.persistence.history.web;
