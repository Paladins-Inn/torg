/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.impl.driver.Driver;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The headless Chromium of the UI tests (ADR-058).
 *
 * <p>The browser is the headless shell of the Chromium that the Playwright version pins. {@link #shared()} installs it
 * when it is missing, starts it once per test JVM, and lets a shutdown hook close it when the JVM ends. A failed start
 * is kept, so every later UI test of the JVM fails at once with the same exception and no new install. Playwright never
 * downloads Firefox, WebKit, or the full Chromium for the UI tests. Each test gets a {@link BrowserContext} of its own
 * from {@link #newContext(UiDevice)}, so cookies and sessions never leak between tests. A browser that cannot be
 * installed or started fails the test: a UI test never skips itself.</p>
 */
public final class UiBrowser implements AutoCloseable {
    private static final String START_FAILURE = "Chromium for the UI tests did not start; the likely causes are missing"
            + " operating-system libraries (install them with 'npx playwright install-deps chromium') or no network"
            + " for the first download of the browser; run with -Dtorg.ui-tests.skip=true to skip the UI tests";
    private static final String SKIP_BROWSER_DOWNLOAD = "PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD";
    private static final String INSTALL = "'playwright install --only-shell chromium'";
    private static final long INSTALL_TIMEOUT_MINUTES = 10;
    private static final SharedBrowser SHARED = new SharedBrowser(
            () -> new UiBrowser(chromiumOnly(UiBrowser::startChromiumInstall, Playwright::create)),
            Runtime.getRuntime()::addShutdownHook);

    private final Playwright playwright;
    private final Browser browser;

    /**
     * Starts Playwright and a headless Chromium.
     *
     * @param playwrightFactory creates the Playwright instance, for example the one of {@link #shared()}
     * @throws IllegalStateException if Playwright or Chromium does not start; the cause tells why
     */
    public UiBrowser(Supplier<Playwright> playwrightFactory) {
        Playwright started = null;
        try {
            started = playwrightFactory.get();
            browser = started.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        } catch (RuntimeException e) {
            if (started != null) {
                started.close();
            }
            throw new IllegalStateException(START_FAILURE, e);
        }
        playwright = started;
    }

    /**
     * @return the browser of this test JVM, installed and started on the first call and closed when the JVM ends
     * @throws IllegalStateException if the browser cannot be installed or does not start; later calls throw the same
     *                               exception again
     */
    public static UiBrowser shared() {
        return SHARED.get();
    }

    /**
     * A factory of Playwright that installs only the headless shell of Chromium.
     *
     * @param installer starts the install of Chromium
     * @param creator   creates Playwright from its options
     * @return a factory that installs Chromium and then creates Playwright without the download of the other browsers;
     *         an install that does not end within 10 minutes is stopped
     */
    static Supplier<Playwright> chromiumOnly(InstallStarter installer,
                                             Function<Playwright.CreateOptions, Playwright> creator) {
        return () -> {
            install(installer);
            return creator.apply(new Playwright.CreateOptions().setEnv(Map.of(SKIP_BROWSER_DOWNLOAD, "1")));
        };
    }

    /**
     * Starts {@code playwright install --only-shell chromium} with the driver of the Playwright version, as its command
     * line does. Headless runs use only the headless shell. A shell that is already installed is kept.
     *
     * @return the running install with its error output merged into its output
     * @throws IOException if the install cannot start
     */
    static Process startChromiumInstall() throws IOException {
        // The internal Driver is used on purpose: the public CLI.main calls System.exit. A Playwright update may need
        // this call to be adapted.
        ProcessBuilder builder = Driver.ensureDriverInstalled(Map.of(), false).createProcessBuilder();
        builder.command().addAll(List.of("install", "--only-shell", "chromium"));
        return builder.redirectErrorStream(true).start();
    }

    private static void install(InstallStarter installer) {
        try {
            Process process = installer.start();
            // Read in parallel: a process that hangs with its output open must not block the timeout.
            CompletableFuture<String> output = CompletableFuture.supplyAsync(() -> read(process.getInputStream()));
            if (!process.waitFor(INSTALL_TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new IllegalStateException(
                        INSTALL + " did not end within " + INSTALL_TIMEOUT_MINUTES + " minutes and was stopped");
            }
            int exitCode = process.exitValue();
            if (exitCode != 0) {
                throw new IllegalStateException(INSTALL + " ended with exit code " + exitCode + ": " + output.join());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(INSTALL + " was interrupted", e);
        }
    }

    private static String read(InputStream output) {
        try {
            return new String(output.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "output not readable: " + e.getMessage();
        }
    }

    /**
     * @param device the device to emulate
     * @return a new, empty browser context with the viewport, pixel ratio, and touch of the device; the caller closes it
     */
    public BrowserContext newContext(UiDevice device) {
        return browser.newContext(device.contextOptions());
    }

    /**
     * Closes the browser and Playwright with all their contexts.
     */
    @Override
    public void close() {
        playwright.close();
    }

    /**
     * Starts the install of Chromium.
     */
    @FunctionalInterface
    interface InstallStarter {
        /**
         * @return the running install
         * @throws IOException if the install cannot start
         */
        Process start() throws IOException;
    }

    /**
     * The browser of a test JVM: started on the first call, then returned on every call. A failed start is kept and
     * thrown again.
     */
    static final class SharedBrowser {
        private final Supplier<UiBrowser> starter;
        private final Consumer<Thread> shutdownHooks;
        private UiBrowser browser;
        private IllegalStateException failure;

        /**
         * @param starter       starts the browser
         * @param shutdownHooks registers the hook that closes the browser when the JVM ends
         */
        SharedBrowser(Supplier<UiBrowser> starter, Consumer<Thread> shutdownHooks) {
            this.starter = starter;
            this.shutdownHooks = shutdownHooks;
        }

        /**
         * @return the browser
         * @throws IllegalStateException if the browser does not start, now or on an earlier call
         */
        synchronized UiBrowser get() {
            if (failure != null) {
                throw failure;
            }
            if (browser == null) {
                try {
                    browser = starter.get();
                } catch (IllegalStateException e) {
                    failure = e;
                    throw e;
                }
                shutdownHooks.accept(new Thread(browser::close, "ui-browser-shutdown"));
            }
            return browser;
        }
    }
}
