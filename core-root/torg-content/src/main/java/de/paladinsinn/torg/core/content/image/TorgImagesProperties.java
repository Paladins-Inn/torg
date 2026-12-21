/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.util.List;

/** Configuration of the shared image function ({@code torg.images}). */
@Getter
@Setter
@ConfigurationProperties("torg.images")
public class TorgImagesProperties {
    /** Maximum accepted image size. */
    private DataSize maxSize = DataSize.ofMegabytes(1);

    /** Path of the upload endpoint (relative to the context path); applications secure it themselves. */
    private String uploadPath = "/api/images";

    /** Roles (without the {@code ROLE_} prefix) that may delete images of other users. */
    private List<String> privilegedRoles = List.of("ORGA", "ADMIN");
}
