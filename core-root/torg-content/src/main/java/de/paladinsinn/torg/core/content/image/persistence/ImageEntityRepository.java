/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Spring Data repository of {@link ImageEntity}. */
public interface ImageEntityRepository extends JpaRepository<ImageEntity, UUID> {
    /**
     * Reads the size and the framing of an image without its binary data.
     *
     * @param id the image.
     * @return the details.
     */
    @Query("""
            select i.id as id, i.width as width, i.height as height, i.framingMode as framingMode,
                   i.focalX as focalX, i.focalY as focalY, i.cropX as cropX, i.cropY as cropY,
                   i.cropWidth as cropWidth, i.cropHeight as cropHeight
              from ImageEntity i where i.id = :id""")
    Optional<ImageDetails> findDetailsById(@Param("id") UUID id);

    /**
     * Reads the size and the framing of several images with one query and without their binary data.
     *
     * @param ids the images.
     * @return the details of the stored images.
     */
    @Query("""
            select i.id as id, i.width as width, i.height as height, i.framingMode as framingMode,
                   i.focalX as focalX, i.focalY as focalY, i.cropX as cropX, i.cropY as cropY,
                   i.cropWidth as cropWidth, i.cropHeight as cropHeight
              from ImageEntity i where i.id in :ids""")
    List<ImageDetails> findDetailsByIdIn(@Param("ids") Collection<UUID> ids);

    /**
     * Gives every image of an owner another owner without reading the binary data.
     *
     * @param owner       the name of the owner.
     * @param replacement the new name.
     * @return the number of changed images.
     */
    @Modifying(flushAutomatically = true)
    @Query("update ImageEntity i set i.owner = :replacement where i.owner = :owner")
    int replaceOwner(@Param("owner") String owner, @Param("replacement") String replacement);
}
