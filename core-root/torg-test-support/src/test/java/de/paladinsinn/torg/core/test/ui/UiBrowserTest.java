/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UiBrowserTest {
    private static final String START_FAILURE = "Chromium for the UI tests did not start; the likely causes are missing"
            + " operating-system libraries (install them with 'npx playwright install-deps chromium') or no network"
            + " for the first download of the browser; run with -Dtorg.ui-tests.skip=true to skip the UI tests";

    @Test
    void startFailureNamesTheSkipProperty() {
        assertThatThrownBy(() -> new UiBrowser(() -> {
            throw new RuntimeException("boom");
        }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("-Dtorg.ui-tests.skip=true")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void launchFailureClosesPlaywright() {
        var closed = new AtomicBoolean();
        Playwright playwright = (Playwright) Proxy.newProxyInstance(Playwright.class.getClassLoader(),
                new Class<?>[]{Playwright.class}, (proxy, method, args) -> {
                    if ("close".equals(method.getName())) {
                        closed.set(true);
                        return null;
                    }
                    throw new IllegalStateException("no browser");
                });

        assertThatThrownBy(() -> new UiBrowser(() -> playwright))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(START_FAILURE)
                .hasRootCauseMessage("no browser");
        assertThat(closed).isTrue();
    }

    @Test
    void chromiumOnlyInstallsChromiumAndSkipsTheDownloadOfOtherBrowsers() {
        var started = new AtomicBoolean();
        var options = new AtomicReference<Playwright.CreateOptions>();
        Playwright playwright = noPlaywright();

        Playwright created = UiBrowser.chromiumOnly(() -> {
            started.set(true);
            return FakeProcess.ends(0, "");
        }, createOptions -> {
            options.set(createOptions);
            return playwright;
        }).get();

        assertThat(created).isSameAs(playwright);
        assertThat(started).isTrue();
        assertThat(options.get().env).containsExactly(Map.entry("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1"));
    }

    @Test
    void failedInstallEndsInTheStartFailure() {
        var created = new AtomicBoolean();

        assertThatThrownBy(() -> new UiBrowser(UiBrowser.chromiumOnly(() -> FakeProcess.ends(1, "no network"),
                createOptions -> {
                    created.set(true);
                    return noPlaywright();
                })))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(START_FAILURE)
                .rootCause().hasMessageContaining("exit code 1").hasMessageContaining("no network");
        assertThat(created).isFalse();
    }

    @Test
    void unreadableInstallOutputIsNamedInTheFailure() {
        assertThatThrownBy(() -> new UiBrowser(UiBrowser.chromiumOnly(
                () -> new FakeProcess(Outcome.ENDS, 1, new FailingInputStream()), createOptions -> noPlaywright())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(START_FAILURE)
                .rootCause().hasMessageContaining("exit code 1").hasMessageContaining("output not readable: gone");
    }

    @Test
    void installThatCannotStartEndsInTheStartFailure() {
        assertThatThrownBy(() -> new UiBrowser(UiBrowser.chromiumOnly(() -> {
            throw new IOException("no driver");
        }, createOptions -> noPlaywright())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(START_FAILURE)
                .hasCauseInstanceOf(UncheckedIOException.class)
                .hasRootCauseMessage("no driver");
    }

    @Test
    void hangingInstallIsStoppedAfterTenMinutes() {
        var process = new FakeProcess(Outcome.HANGS, 0, InputStream.nullInputStream());

        assertThatThrownBy(() -> new UiBrowser(UiBrowser.chromiumOnly(() -> process,
                createOptions -> noPlaywright())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(START_FAILURE)
                .rootCause().hasMessageContaining("did not end within 10 minutes");
        assertThat(process.waitedMinutes).isEqualTo(10);
        assertThat(process.destroyed).isTrue();
    }

    @Test
    void interruptedInstallEndsInTheStartFailureAndKeepsTheInterrupt() {
        try {
            assertThatThrownBy(() -> new UiBrowser(UiBrowser.chromiumOnly(
                    () -> new FakeProcess(Outcome.INTERRUPTED, 0, InputStream.nullInputStream()),
                    createOptions -> noPlaywright())))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage(START_FAILURE)
                    .rootCause().isInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void sharedBrowserCachesAFailedStartAndRethrowsIt() {
        var starts = new AtomicInteger();
        var hooks = new AtomicInteger();
        var failure = new IllegalStateException(START_FAILURE);
        var shared = new UiBrowser.SharedBrowser(() -> {
            starts.incrementAndGet();
            throw failure;
        }, hook -> hooks.incrementAndGet());

        assertThatThrownBy(shared::get).isSameAs(failure);
        assertThatThrownBy(shared::get).isSameAs(failure);
        assertThat(starts).hasValue(1);
        assertThat(hooks).hasValue(0);
    }

    private static Playwright noPlaywright() {
        return (Playwright) Proxy.newProxyInstance(Playwright.class.getClassLoader(),
                new Class<?>[]{Playwright.class}, (proxy, method, args) -> {
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private enum Outcome { ENDS, HANGS, INTERRUPTED }

    /** An install process without an operating system process. */
    private static final class FakeProcess extends Process {
        private final Outcome outcome;
        private final int exitCode;
        private final InputStream output;
        private long waitedMinutes;
        private boolean destroyed;

        FakeProcess(Outcome outcome, int exitCode, InputStream output) {
            this.outcome = outcome;
            this.exitCode = exitCode;
            this.output = output;
        }

        static FakeProcess ends(int exitCode, String output) {
            return new FakeProcess(Outcome.ENDS, exitCode,
                    new ByteArrayInputStream(output.getBytes(StandardCharsets.UTF_8)));
        }

        @Override
        public OutputStream getOutputStream() {
            return OutputStream.nullOutputStream();
        }

        @Override
        public InputStream getInputStream() {
            return output;
        }

        @Override
        public InputStream getErrorStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public int waitFor() {
            throw new UnsupportedOperationException("the install waits with a timeout");
        }

        @Override
        public boolean waitFor(long timeout, TimeUnit unit) throws InterruptedException {
            waitedMinutes = unit.toMinutes(timeout);
            if (outcome == Outcome.INTERRUPTED) {
                throw new InterruptedException("interrupted");
            }
            return outcome == Outcome.ENDS;
        }

        @Override
        public int exitValue() {
            return exitCode;
        }

        @Override
        public void destroy() {
            destroyed = true;
        }

        @Override
        public Process destroyForcibly() {
            destroyed = true;
            return this;
        }
    }

    /** The output of an install that cannot be read. */
    private static final class FailingInputStream extends InputStream {
        @Override
        public int read() throws IOException {
            throw new IOException("gone");
        }
    }

    @Nested
    @UiTest
    class InTheBrowser {
        @ParameterizedTest
        @EnumSource(UiDevice.class)
        void newContextHasTheDeviceViewport(UiDevice device) {
            int expected = device.contextOptions().viewportSize.orElseThrow().width;

            try (BrowserContext context = UiBrowser.shared().newContext(device)) {
                Page page = context.newPage();

                assertThat(page.viewportSize().width).isEqualTo(expected);
            }
        }

        @Test
        void sharedIsOneBrowserPerJvm() {
            assertThat(UiBrowser.shared()).isSameAs(UiBrowser.shared());
        }

        @Test
        void closeEndsAnOwnBrowser() {
            var browser = new UiBrowser(UiBrowser.chromiumOnly(UiBrowser::startChromiumInstall, Playwright::create));
            BrowserContext context = browser.newContext(UiDevice.DESKTOP);

            browser.close();

            assertThatThrownBy(context::newPage).isInstanceOf(RuntimeException.class);
        }
    }
}
