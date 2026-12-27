/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The domain events of the user profiles (ADR-064): the creation at the first login, the change of the name, the change
 * of the roles, the closing of an account, and the deletion by the purge. The use cases publish them through the driven
 * port {@code UserProfileEventPublisher} in the transaction of the change, so an application derives events of its own
 * from them, for example the DCIS the event {@code JudgeRoleLost} (ADR-060) and its published events of the user
 * profiles (ADR-003). Framework-free.
 */
package de.paladinsinn.torg.core.security.domain.event;
