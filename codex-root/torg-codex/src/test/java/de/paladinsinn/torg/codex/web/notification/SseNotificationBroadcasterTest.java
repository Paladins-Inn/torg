/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationQuery;
import gg.jte.TemplateEngine;
import gg.jte.TemplateOutput;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Failure paths of {@link SseNotificationBroadcaster}: unusable events and channel IDs, streams that fail while
 * they connect, stale streams, container errors, and responses that are already gone (ADR-024).
 */
class SseNotificationBroadcasterTest {

    private static final String CHANNEL = "channel-1";

    private final UserNotificationQuery notificationQuery = mock(UserNotificationQuery.class);
    private final ToastViewModelMapper toastMapper = mock(ToastViewModelMapper.class);
    private final TemplateEngine templateEngine = mock(TemplateEngine.class);
    private final SseNotificationBroadcaster broadcaster = new SseNotificationBroadcaster(
            notificationQuery, toastMapper, templateEngine, Duration.ofMinutes(1));

    @Test
    void streamThatFailsWhileConnectingIsRemovedAndCompleted() {
        when(notificationQuery.pending(CHANNEL)).thenThrow(new IllegalStateException("store unavailable"));

        SseEmitter emitter = broadcaster.subscribe(CHANNEL, NotificationSurface.CODEX);

        assertThat(broadcaster.activeEmitterCount(CHANNEL)).isZero();
        assertThatThrownBy(() -> emitter.send("late"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already completed");
    }

    @Test
    void unusableEventsAndChannelsWithoutStreamsAreIgnored() {
        UserNotification notification = notification();

        broadcaster.onNotificationPublished(null);
        broadcaster.onNotificationPublished(new UserNotificationPublished(null, notification));
        broadcaster.onNotificationPublished(new UserNotificationPublished(CHANNEL, null));
        broadcaster.onNotificationPublished(new UserNotificationPublished(CHANNEL, notification));

        verifyNoInteractions(toastMapper, templateEngine);
    }

    @Test
    void staleStreamIsDroppedWhileTheOtherStreamsOfTheChannelStay() {
        when(notificationQuery.pending(CHANNEL)).thenReturn(List.of());
        when(toastMapper.toViewModel(any())).thenReturn(new ToastViewModel(null, null, null));
        renderTemplatesAs("<div class=\"toast\"></div>");
        SseEmitter stale = broadcaster.subscribe(CHANNEL, NotificationSurface.CODEX);
        broadcaster.subscribe(CHANNEL, NotificationSurface.CODEX);
        stale.complete();

        broadcaster.onNotificationPublished(new UserNotificationPublished(CHANNEL, notification()));

        assertThat(broadcaster.activeEmitterCount(CHANNEL)).isEqualTo(1);
        verify(templateEngine, times(1)).render(anyString(), anyMap(), any(TemplateOutput.class));
    }

    @Test
    void syncStatusIsRenderedOnceForAllReaderStreamsOfTheChannel() {
        when(notificationQuery.pending(CHANNEL)).thenReturn(List.of());
        renderTemplatesAs("<span class=\"sync\"></span>");
        broadcaster.subscribe(CHANNEL, NotificationSurface.CODEX);
        broadcaster.subscribe(CHANNEL, NotificationSurface.ADMIN);
        broadcaster.subscribe(CHANNEL, NotificationSurface.CODEX);

        broadcaster.pushSyncStatus(" " + CHANNEL + " ", SyncIndicator.RUNNING);

        verify(templateEngine, times(1)).render(
                eq(SseNotificationBroadcaster.SYNC_STATUS_TEMPLATE), anyMap(), any(TemplateOutput.class));
        assertThat(broadcaster.activeEmitterCount(CHANNEL)).isEqualTo(3);
    }

    @Test
    void blankChannelIdsHaveNoStreams() {
        when(notificationQuery.pending(CHANNEL)).thenReturn(List.of());
        broadcaster.subscribe(CHANNEL, NotificationSurface.CODEX);

        broadcaster.closeChannel(null);
        broadcaster.closeChannel("  ");
        broadcaster.pushSyncStatus("other-channel", SyncIndicator.RUNNING);

        assertThat(broadcaster.activeEmitterCount(null)).isZero();
        assertThat(broadcaster.activeEmitterCount(" ")).isZero();
        assertThat(broadcaster.activeEmitterCount(CHANNEL)).isEqualTo(1);
        verifyNoInteractions(templateEngine);
    }

    @Test
    void pendingNotificationsAreFlushedOnConnect() throws Exception {
        UserNotification first = notification();
        UserNotification last = notification();
        when(notificationQuery.pending(CHANNEL)).thenReturn(List.of(first, last));
        when(toastMapper.toViewModels(List.of(first, last))).thenReturn(List.of());
        renderTemplatesAs("<div class=\"toast\"></div>");
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new StreamController(broadcaster)).build();

        MvcResult opened = mockMvc.perform(get("/stream").accept(MediaType.TEXT_EVENT_STREAM)).andReturn();

        assertThat(opened.getResponse().getContentAsString())
                .contains(":connected")
                .contains("id:" + last.id())
                .contains("event:toast")
                .contains("data: <div class=\"toast\"></div>");
        verify(templateEngine).render(eq(NotificationSurface.CODEX.templateName()), anyMap(),
                any(TemplateOutput.class));
    }

    @Test
    void containerErrorRemovesTheStream() throws Exception {
        when(notificationQuery.pending(CHANNEL)).thenReturn(List.of());
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new StreamController(broadcaster)).build();
        MvcResult opened = mockMvc.perform(get("/stream").accept(MediaType.TEXT_EVENT_STREAM)).andReturn();
        assertThat(opened.getRequest().isAsyncStarted()).isTrue();
        assertThat(broadcaster.activeEmitterCount(CHANNEL)).isEqualTo(1);

        MockAsyncContext asyncContext = (MockAsyncContext) opened.getRequest().getAsyncContext();
        for (AsyncListener listener : asyncContext.getListeners()) {
            listener.onError(new AsyncEvent(asyncContext, new IOException("Broken pipe")));
        }

        assertThat(broadcaster.activeEmitterCount(CHANNEL)).isZero();
    }

    @Test
    void closingAStreamWhoseResponseIsGoneStillRemovesTheChannel() throws Exception {
        when(notificationQuery.pending(CHANNEL)).thenReturn(List.of());
        AtomicBoolean responseGone = new AtomicBoolean(false);
        Filter recycledResponse = (request, response, chain) -> chain.doFilter(request,
                new HttpServletResponseWrapper((HttpServletResponse) response) {
                    @Override
                    public void flushBuffer() throws IOException {
                        if (responseGone.get()) {
                            throw new IllegalStateException("The response object has been recycled");
                        }
                        super.flushBuffer();
                    }
                });
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new StreamController(broadcaster))
                .addFilters(recycledResponse)
                .build();
        MvcResult opened = mockMvc.perform(get("/stream").accept(MediaType.TEXT_EVENT_STREAM)).andReturn();
        assertThat(opened.getResponse().getContentAsString()).contains(":connected");
        responseGone.set(true);

        assertThatCode(() -> broadcaster.closeChannel(CHANNEL)).doesNotThrowAnyException();

        assertThat(broadcaster.activeEmitterCount(CHANNEL)).isZero();
    }

    private void renderTemplatesAs(final String html) {
        doAnswer(invocation -> {
            invocation.<TemplateOutput>getArgument(2).writeContent(html);
            return null;
        }).when(templateEngine).render(anyString(), anyMap(), any(TemplateOutput.class));
    }

    private static UserNotification notification() {
        return new UserNotification(UUID.randomUUID(), NotificationSeverity.INFO, "Library updated",
                "Two publications were added.", Instant.parse("2026-12-16T10:00:00Z"), null);
    }

    @RestController
    static class StreamController {
        private final SseNotificationBroadcaster broadcaster;

        StreamController(final SseNotificationBroadcaster broadcaster) {
            this.broadcaster = broadcaster;
        }

        @GetMapping("/stream")
        SseEmitter stream() {
            return broadcaster.subscribe(CHANNEL, NotificationSurface.CODEX);
        }
    }
}
