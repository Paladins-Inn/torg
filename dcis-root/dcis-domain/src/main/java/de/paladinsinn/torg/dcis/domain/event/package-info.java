/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * Framework-free domain events of the Delphi Council Information System (DCIS). The use cases publish them through the
 * driven port {@code DcisEventPort}; an adapter of the module {@code dcis} hands them to Spring and its listeners, in
 * the transaction of the use case (ADR-060).
 */
package de.paladinsinn.torg.dcis.domain.event;
