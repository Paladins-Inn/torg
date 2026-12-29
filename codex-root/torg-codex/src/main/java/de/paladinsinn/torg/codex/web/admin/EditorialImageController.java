/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialApiErrors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.domain.model.ImageReference;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.content.image.web.ImageFieldView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.View;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Changes the images of a record of the editorial catalog, such as the logo of a faction (ADR-025, ADR-042): a page of
 * its own with the shared image field of {@code torg-content}, so the main form stays free of file uploads. A new image
 * is stored in the shared image function, and the record then refers to it through the shared rules of
 * {@link EditorialCatalog}. If the record refuses the change, the new images are deleted again. A replaced image stays
 * stored, because another system may still have to read it from its address.
 */
@Controller
@RequestMapping(EditorialActionPages.BASE + "{area}/{id}/images")
@RequiredArgsConstructor
class EditorialImageController {
    private static final String VIEW = "admin/pages/catalogImages";
    private static final String FILE = "File";
    private static final String REMOVE = "Remove";
    private final EditorialCatalog catalog;
    private final EditorialActionPages pages;
    private final ImageCommand images;
    private final ImageCallerResolver callers;

    /** Shows the images of the record. */
    @GetMapping
    String show(@PathVariable final String area, @PathVariable final UUID id, final Model model,
                final HttpServletRequest request, final HttpServletResponse response) {
        return page(area, id, null, model, request, response);
    }

    /** Stores the chosen files, removes the marked images, and saves the record. */
    @PostMapping
    String save(@PathVariable final String area, @PathVariable final UUID id, @RequestParam final long revision,
                @RequestParam final Map<String, MultipartFile> files, @RequestParam final MultiValueMap<String, String> form,
                final Authentication authentication, final Model model, final HttpServletRequest request,
                final HttpServletResponse response) {
        ImageCaller caller = callers.resolve(authentication, false);
        List<UUID> uploaded = new ArrayList<>();
        try {
            Map<String, Object> values = new LinkedHashMap<>();
            for (var field : fields(area, id)) {
                MultipartFile file = files.get(field.key() + FILE);
                if (file != null && !file.isEmpty()) {
                    UUID image = upload(field, file, caller);
                    uploaded.add(image);
                    values.put(field.key(), ImageReference.address(image));
                } else if (form.containsKey(field.key() + REMOVE)) {
                    values.put(field.key(), null);
                }
            }
            if (!values.isEmpty()) {
                catalog.update(area, id, revision, new EditorialCatalog.Change(values, null));
            }
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + EditorialActionPages.BASE + area + "/" + id;
        } catch (EditorialCatalogException failure) {
            uploaded.forEach(image -> images.delete(image, caller.forOwnUpload()));
            if (!EditorialActionPages.explainable(failure)) {
                return pages.failed(failure, model, request, response);
            }
            response.setStatus(EditorialApiErrors.status(failure.reason()).value());
            return page(area, id, failure, model, request, response);
        }
    }

    private List<EditorialCatalog.Field> fields(final String area, final UUID id) {
        var fields = catalog.fields(area, id).stream().filter(field -> field.kind() == EditorialCatalog.Kind.IMAGE).toList();
        if (fields.isEmpty()) {
            throw EditorialCatalogException.notFound();
        }
        return fields;
    }

    private UUID upload(final EditorialCatalog.Field field, final MultipartFile file, final ImageCaller caller) {
        try {
            return images.upload(file.getBytes(), caller).getId();
        } catch (InvalidImageException refused) {
            throw invalid(field, String.join(" ", refused.violations()));
        } catch (IOException unreadable) {
            throw invalid(field, "The file could not be read. Choose it again.");
        }
    }

    private static EditorialCatalogException invalid(final EditorialCatalog.Field field, final String message) {
        return EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(field.key(), "image", message)));
    }

    private String page(final String area, final UUID id, final EditorialCatalogException problem, final Model model,
                        final HttpServletRequest request, final HttpServletResponse response) {
        try {
            var record = catalog.read(area, id);
            String name = record.summary().name();
            var inputs = fields(area, id).stream().map(field -> input(field, name, record.values().get(field.key()),
                    problem)).toList();
            model.addAttribute(EditorialActionPages.MODEL, new EditorialViews.ImagesPage(
                    pages.chrome((problem == null ? "" : "Error: ") + "Images of " + name, area, request), area,
                    EditorialActionPages.label(area), id, name, record.revision(), inputs,
                    problem == null ? null : problem.getMessage()));
            return VIEW;
        } catch (EditorialCatalogException failure) {
            return pages.failed(failure, model, request, response);
        }
    }

    private static EditorialViews.ImageInput input(final EditorialCatalog.Field field, final String name,
                                                   final Object address, final EditorialCatalogException problem) {
        String error = problem == null ? "" : problem.issues().stream().filter(issue -> field.key().equals(issue.field()))
                .map(EditorialCatalog.Issue::message).collect(Collectors.joining(" "));
        return new EditorialViews.ImageInput(field.label(), ImageFieldView.builder().id("image-" + field.key())
                .fileName(field.key() + FILE).removeName(field.key() + REMOVE).src((String) address)
                .alt(field.label() + " of " + name).previewClass("torg-image-preview codex-image-preview")
                .error(error.isEmpty() ? null : error).build());
    }
}
