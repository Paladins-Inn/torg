/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The domain events of the user profiles (ADR-064): the change of the roles and the closing of an account. The use
 * cases publish them through the driven port {@code UserProfileEventPublisher} in the transaction of the change, so an
 * application derives events of its own from them, for example the DCIS the event {@code JudgeRoleLost} (ADR-060).
 * Framework-free.
 */
package de.paladinsinn.torg.core.security.domain.event;
