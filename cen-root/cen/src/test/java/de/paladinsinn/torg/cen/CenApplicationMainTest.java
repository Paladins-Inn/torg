/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.mockito.Mockito.mockStatic;

class CenApplicationMainTest {
    @Test
    void mainStartsTheSpringApplication() {
        String[] args = {"--spring.profiles.active=dev"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            CenApplication.main(args);

            spring.verify(() -> SpringApplication.run(CenApplication.class, args));
        }
    }
}
