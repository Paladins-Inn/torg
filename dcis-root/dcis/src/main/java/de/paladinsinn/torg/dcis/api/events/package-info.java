/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The adapter of the domain events of the DCIS (ADR-060): it publishes them as Spring events, and its listeners call
 * the use cases synchronously, in the transaction of the use case that published the event.
 */
package de.paladinsinn.torg.dcis.api.events;
