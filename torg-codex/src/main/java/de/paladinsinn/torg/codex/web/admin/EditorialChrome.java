package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Builds the shared chrome of the admin pages: title, CSRF metadata, toast region and the signed-in editor's display
 * name (FR-017), never the identity provider's subject or issuer.
 */
@Component
@RequiredArgsConstructor
class EditorialChrome {
    private static final String SUFFIX = " · Torg Codex Administration";
    private final WebNotificationSupport notifications;
    private final EditorialDisplayNames names;

    EditorialViews.Chrome of(String title, HttpServletRequest request) {
        return new EditorialViews.Chrome(title + SUFFIX, CsrfViewModel.fromRequest(request),
                notifications.buildAdminToastRegion(request), editor());
    }

    private String editor() {
        try {
            return names.current().displayName();
        } catch (EditorialCatalogException withoutEditor) {
            return null;
        }
    }
}
