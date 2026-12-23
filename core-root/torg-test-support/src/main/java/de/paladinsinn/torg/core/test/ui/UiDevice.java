/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.Browser;

/**
 * The devices on which the UI tests check a page (ADR-058).
 *
 * <p>The ids are fixed, because the screenshot paths use them. Playwright for Java has no public device registry, so
 * {@link #PHONE} and {@link #TABLET} copy the descriptors {@code Pixel 10} and {@code iPad (gen 7)} of the registry of
 * the pinned Playwright version. The tablet is the one in portrait at the breakpoint {@code md} of Bootstrap; the
 * desktop is a common laptop screen. Every device uses the locale {@code en-GB} and the time zone {@code UTC}, so a page
 * renders alike on every machine.</p>
 */
public enum UiDevice {
    /** A current Pixel phone. */
    PHONE("phone", 360, 732, 3.0, true,
            "Mozilla/5.0 (Linux; Android 16; Pixel 10) AppleWebKit/537.36 (KHTML, like Gecko)"
                    + " Chrome/161.0.8219.4 Mobile Safari/537.36"),
    /** An iPad in portrait. */
    TABLET("tablet", 810, 1080, 2.0, true,
            "Mozilla/5.0 (iPad; CPU OS 12_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko)"
                    + " Version/27.2 Mobile/15E148 Safari/604.1"),
    /** A desktop browser with 1366 × 768 pixels. */
    DESKTOP("desktop", 1366, 768, 1.0, false,
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko)"
                    + " Chrome/161.0.8219.4 Safari/537.36");

    private static final String LOCALE = "en-GB";
    private static final String TIME_ZONE = "UTC";

    private final String id;
    private final int width;
    private final int height;
    private final double deviceScaleFactor;
    private final boolean touch;
    private final String userAgent;

    UiDevice(String id, int width, int height, double deviceScaleFactor, boolean touch, String userAgent) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.deviceScaleFactor = deviceScaleFactor;
        this.touch = touch;
        this.userAgent = userAgent;
    }

    /**
     * @return the id of the device in screenshot paths: {@code phone}, {@code tablet}, or {@code desktop}
     */
    public String id() {
        return id;
    }

    /**
     * @return the options of a browser context that emulates the device
     */
    public Browser.NewContextOptions contextOptions() {
        return new Browser.NewContextOptions()
                .setViewportSize(width, height)
                .setDeviceScaleFactor(deviceScaleFactor)
                .setIsMobile(touch)
                .setHasTouch(touch)
                .setUserAgent(userAgent)
                .setLocale(LOCALE)
                .setTimezoneId(TIME_ZONE);
    }
}
