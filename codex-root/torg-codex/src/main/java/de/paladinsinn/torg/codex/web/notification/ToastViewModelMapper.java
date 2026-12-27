/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.api.mapper.TorgMappingSupport;
import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.NotificationActionKind;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.Locale;

/**
 * MapStruct mapper translating framework-free {@link UserNotification} values into composed
 * {@link ToastViewModel} presentation records (ADR-014, ADR-024).
 */
@Mapper(componentModel = "spring", uses = TorgMappingSupport.class)
public interface ToastViewModelMapper {

    int AUTO_DISMISS_DELAY_MS = 6_000;

    @Mapping(target = "content", expression = "java(toContent(notification))")
    @Mapping(target = "presentation", expression = "java(toPresentation(notification.severity(), notification.action() != null))")
    @Mapping(target = "action", source = "action")
    ToastViewModel toViewModel(UserNotification notification);

    List<ToastViewModel> toViewModels(List<UserNotification> notifications);

    default ToastContent toContent(final UserNotification notification) {
        String rawId = notification.id().toString();
        return new ToastContent("toast-" + rawId, rawId, notification.title(), notification.message());
    }

    /**
     * @param severity  the severity of the notification.
     * @param hasAction whether the toast carries an action; such a toast stays until the user closes it (A11Y-15).
     * @return the presentation of the toast.
     */
    default ToastPresentation toPresentation(final NotificationSeverity severity, final boolean hasAction) {
        String key = severity.name().toLowerCase(Locale.ROOT);
        String icon = switch (severity) {
            case INFO -> "bi-info-circle-fill text-info";
            case SUCCESS -> "bi-check-circle-fill text-success";
            case WARNING -> "bi-exclamation-triangle-fill text-warning";
            case ERROR -> "bi-x-octagon-fill text-danger";
        };
        boolean autoHide = severity.autoDismiss() && !hasAction;
        int delay = autoHide ? AUTO_DISMISS_DELAY_MS : 0;
        return new ToastPresentation(key, icon, autoHide, delay);
    }

    default ToastActionView toActionView(final NotificationAction action) {
        if (action == null) {
            return null;
        }
        String kind = action.kind() == NotificationActionKind.RELOAD_CURRENT_PAGE ? "reload" : "navigate";
        return new ToastActionView(action.label(), kind, action.targetPath());
    }
}
