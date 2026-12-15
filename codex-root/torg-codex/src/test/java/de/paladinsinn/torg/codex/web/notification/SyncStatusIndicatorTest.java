/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruSessionSyncState;
import de.paladinsinn.torg.codex.web.admin.AdminNotificationController;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import gg.jte.Content;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Library sync indicator, notification bell markup and live {@code sync-status} SSE push
 * (ADR-024 decision 5).
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class SyncStatusIndicatorTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private WebNotificationSupport notificationSupport;

    @Autowired
    private SseNotificationBroadcaster broadcaster;

    @Autowired
    private TemplateEngine templateEngine;

    @Test
    void syncStatusIsPushedToReaderStreamsButNotToAdminStreams() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String channelId = channelFor(session);
        MockMvc reader = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
        MockMvc admin = MockMvcBuilders.standaloneSetup(new AdminNotificationController(notificationSupport)).build();

        MvcResult readerStream = reader.perform(get(WebNotificationSupport.CODEX_STREAM_ENDPOINT)
                .session(session).accept(MediaType.TEXT_EVENT_STREAM)).andReturn();
        MvcResult adminStream = admin.perform(get(WebNotificationSupport.ADMIN_STREAM_ENDPOINT)
                .session(session).accept(MediaType.TEXT_EVENT_STREAM)).andReturn();

        broadcaster.pushSyncStatus(" " + channelId + " ", SyncIndicator.RUNNING);
        broadcaster.pushSyncStatus(channelId, SyncIndicator.FAILED);

        assertThat(readerStream.getResponse().getContentAsString())
                .contains("event:" + SseNotificationBroadcaster.SYNC_STATUS_EVENT)
                .contains("data-sync-state=\"running\"", "Loading library", "data-sync-state=\"failed\"");
        assertThat(adminStream.getResponse().getContentAsString())
                .doesNotContain(SseNotificationBroadcaster.SYNC_STATUS_EVENT);
        broadcaster.closeChannel(channelId);
    }

    @Test
    void invalidPushesAreIgnoredAndStaleEmittersAreDropped() {
        String channelId = "sync-push-" + UUID.randomUUID();
        broadcaster.pushSyncStatus(null, SyncIndicator.RUNNING);
        broadcaster.pushSyncStatus(" ", SyncIndicator.RUNNING);
        broadcaster.pushSyncStatus(channelId, null);
        broadcaster.pushSyncStatus(channelId, SyncIndicator.RUNNING);

        SseEmitter emitter = broadcaster.subscribe(channelId, NotificationSurface.CODEX);
        emitter.complete();
        assertThat(broadcaster.activeEmitterCount(channelId)).isEqualTo(1);

        broadcaster.pushSyncStatus(channelId, SyncIndicator.UPDATED);

        assertThat(broadcaster.activeEmitterCount(channelId)).isZero();
    }

    @Test
    void readerRegionCarriesTheSessionSyncStateOnlyForSignedInReaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);
        assertThat(notificationSupport.buildReaderToastRegion(request, true).syncIndicator())
                .isEqualTo(SyncIndicator.NONE);

        session.setAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY,
                DriveThruSessionSyncState.running(UUID.randomUUID(), Instant.now()));
        assertThat(notificationSupport.buildReaderToastRegion(request, true).syncIndicator())
                .isEqualTo(SyncIndicator.RUNNING);
        assertThat(notificationSupport.buildReaderToastRegion(request, false).syncIndicator())
                .isEqualTo(SyncIndicator.NONE);
        assertThat(notificationSupport.buildAdminToastRegion(request).syncIndicator())
                .isEqualTo(SyncIndicator.NONE);
        assertThat(notificationSupport.buildReaderToastRegion(null, true).syncIndicator())
                .isEqualTo(SyncIndicator.NONE);
        assertThat(notificationSupport.buildReaderToastRegion(new MockHttpServletRequest(), false).syncIndicator())
                .isEqualTo(SyncIndicator.NONE);
    }

    @Test
    void invalidatedSessionYieldsNoIndicator() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(true)).thenReturn(session);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(ApiKeySessionAuthentication.NOTIFICATION_CHANNEL_ATTR))
                .thenReturn("sync-invalidated-" + UUID.randomUUID());
        when(session.getAttribute(DriveThruSessionSyncState.SYNC_STATE_KEY))
                .thenThrow(new IllegalStateException("invalidated"));

        assertThat(notificationSupport.buildReaderToastRegion(request, true).syncIndicator())
                .isEqualTo(SyncIndicator.NONE);
    }

    @Test
    void regionDefaultsToNoIndicator() {
        assertThat(new ToastRegionViewModel(List.of(), null, null, null).syncIndicator())
                .isEqualTo(SyncIndicator.NONE);
        assertThat(ToastRegionViewModel.empty().syncIndicator()).isEqualTo(SyncIndicator.NONE);
    }

    @Test
    void syncStatusFragmentRendersEveryState() {
        assertThat(renderSync(SyncIndicator.NONE)).isBlank();
        assertThat(renderSync(SyncIndicator.RUNNING)).contains("data-sync-state=\"running\"", "spinner-border");
        assertThat(renderSync(SyncIndicator.UPDATED)).contains("data-sync-state=\"updated\"", "data-reload-page");
        assertThat(renderSync(SyncIndicator.FAILED)).contains("data-sync-state=\"failed\"", "Library sync failed");
        assertThat(renderSync(SyncIndicator.REAUTH_REQUIRED))
                .contains("data-sync-state=\"reauth\"", "href=\"/login\"");
        assertThat(renderSync(SyncIndicator.INTERRUPTED))
                .contains("data-sync-state=\"interrupted\"", "spinner-border", "Library sync restarting");
        assertThat(renderSync(SyncIndicator.CANCELLING))
                .contains("data-sync-state=\"cancelling\"", "spinner-border", "Cancelling library sync");
    }

    @Test
    void onlyARunningOrInterruptedSyncOffersTheCancelButton() {
        for (SyncIndicator cancellable : List.of(SyncIndicator.RUNNING, SyncIndicator.INTERRUPTED)) {
            assertThat(renderSync(cancellable)).as("indicator %s", cancellable)
                    .contains("data-sync-cancel", "aria-label=\"Cancel the library sync\"", "Cancel sync");
        }
        for (SyncIndicator other : List.of(SyncIndicator.NONE, SyncIndicator.UPDATED, SyncIndicator.FAILED,
                SyncIndicator.REAUTH_REQUIRED, SyncIndicator.CANCELLING)) {
            assertThat(renderSync(other)).as("indicator %s", other).doesNotContain("data-sync-cancel");
        }
    }

    @Test
    void readerLayoutShowsBellAndSyncIndicatorOnlyWhenSignedIn() {
        ToastRegionViewModel region = new ToastRegionViewModel(List.of(), "/notifications/stream",
                "/notifications/ack", SyncIndicator.RUNNING);
        String signedIn = renderReader(true, region);
        String signedOut = renderReader(false, ToastRegionViewModel.empty());

        assertThat(signedIn)
                .contains("data-notification-history=\"true\"", "data-notification-bell", "dropend", "{\"strategy\":\"fixed\"}")
                .contains("data-sync-state=\"running\"");
        assertThat(signedIn.split("data-notification-bell", -1)).hasSize(3);
        assertThat(signedIn.split("data-sync-status", -1)).hasSize(3);
        assertThat(signedOut)
                .contains("data-notification-history=\"false\"")
                .doesNotContain("data-notification-bell", "data-sync-status");
    }

    @Test
    void adminLayoutShowsBellWithHistoryEnabled() {
        StringOutput out = new StringOutput();
        Content content = output -> output.writeContent("<p>Admin</p>");
        templateEngine.render("admin/layout/page.jte", Map.of("content", content, "editor", "Ed"), out);

        assertThat(out.toString())
                .contains("data-notification-history=\"true\"", "id=\"admin-editor\" href=\"/admin/editors\"")
                .doesNotContain("data-sync-status");
        assertThat(out.toString().split("data-notification-bell", -1)).hasSize(3);

        StringOutput noEditor = new StringOutput();
        templateEngine.render("admin/layout/page.jte", Map.of("content", content), noEditor);
        assertThat(noEditor.toString()).doesNotContain("id=\"admin-editor\"").contains("data-notification-bell");
    }

    private String channelFor(final MockHttpSession session) {
        MockHttpServletRequest seed = new MockHttpServletRequest();
        seed.setSession(session);
        return notificationSupport.getOrCreateChannelId(seed, true);
    }

    private String renderSync(final SyncIndicator indicator) {
        StringOutput out = new StringOutput();
        templateEngine.render(SseNotificationBroadcaster.SYNC_STATUS_TEMPLATE, Map.of("indicator", indicator), out);
        return out.toString();
    }

    private String renderReader(final boolean signedIn, final ToastRegionViewModel region) {
        StringOutput out = new StringOutput();
        Content content = output -> output.writeContent("<p>Reader</p>");
        templateEngine.render("codex/layout/page.jte", Map.of(
                "nav", NavContextViewModel.create(null, signedIn),
                "toastRegion", region,
                "content", content), out);
        return out.toString();
    }
}
