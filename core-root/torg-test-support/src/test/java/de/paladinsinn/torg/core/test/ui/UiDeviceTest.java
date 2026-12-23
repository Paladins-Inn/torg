/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.options.ViewportSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class UiDeviceTest {
    @Test
    void idsAreStable() {
        assertThat(UiDevice.values()).extracting(UiDevice::id).containsExactly("phone", "tablet", "desktop");
    }

    @Test
    void viewportsGrowFromPhoneToDesktop() {
        int phone = viewport(UiDevice.PHONE).width;
        int tablet = viewport(UiDevice.TABLET).width;
        int desktop = viewport(UiDevice.DESKTOP).width;

        assertThat(phone).isLessThan(tablet);
        assertThat(tablet).isLessThan(desktop);
        assertThat(desktop).isEqualTo(1366);
        assertThat(viewport(UiDevice.DESKTOP).height).isEqualTo(768);
    }

    @Test
    void phoneAndTabletAreTouchDevicesAndTheDesktopIsNot() {
        assertThat(UiDevice.PHONE.contextOptions().isMobile).isTrue();
        assertThat(UiDevice.PHONE.contextOptions().hasTouch).isTrue();
        assertThat(UiDevice.TABLET.contextOptions().isMobile).isTrue();
        assertThat(UiDevice.TABLET.contextOptions().hasTouch).isTrue();
        assertThat(UiDevice.DESKTOP.contextOptions().isMobile).isFalse();
        assertThat(UiDevice.DESKTOP.contextOptions().hasTouch).isFalse();
        assertThat(UiDevice.DESKTOP.contextOptions().deviceScaleFactor).isEqualTo(1.0);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void everyDeviceRendersInBritishEnglishAndUtc(UiDevice device) {
        assertThat(device.contextOptions().locale).isEqualTo("en-GB");
        assertThat(device.contextOptions().timezoneId).isEqualTo("UTC");
    }

    private static ViewportSize viewport(UiDevice device) {
        return device.contextOptions().viewportSize.orElseThrow();
    }
}
