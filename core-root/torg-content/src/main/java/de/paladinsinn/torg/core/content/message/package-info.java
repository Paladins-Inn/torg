/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/**
 * The shared messages to users (ADR-024): the toasts, the notification history behind the bell, and the row of the
 * profile button and the bell. The JTE fragments {@code torg/messages/toastRegion.jte}, {@code toast.jte},
 * {@code bell.jte}, and {@code profileRow.jte} take the texts of
 * {@link de.paladinsinn.torg.core.content.message.MessageTexts}; the script {@code /torg/js/messages.js} and the
 * stylesheet {@code /torg/css/messages.css} belong to them.
 * {@link de.paladinsinn.torg.core.content.message.UserToasts} delivers the toasts that the listeners of the domain
 * events and the web layer ask for with {@code UserToastRequested}.
 */
package de.paladinsinn.torg.core.content.message;
