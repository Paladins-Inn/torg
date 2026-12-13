/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.mockito.Mockito.mockStatic;

class DcisApplicationMainTest {
    @Test
    void mainStartsTheSpringApplication() {
        String[] args = {"--spring.profiles.active=dev"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            DcisApplication.main(args);

            spring.verify(() -> SpringApplication.run(DcisApplication.class, args));
        }
    }
}
