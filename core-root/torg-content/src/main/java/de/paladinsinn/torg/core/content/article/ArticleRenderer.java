/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import com.vladsch.flexmark.ast.Image;
import com.vladsch.flexmark.ast.Text;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.parser.ParserEmulationProfile;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.ast.NodeVisitor;
import com.vladsch.flexmark.util.ast.VisitHandler;
import com.vladsch.flexmark.util.data.MutableDataSet;
import com.vladsch.flexmark.util.sequence.BasedSequence;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import lombok.extern.slf4j.Slf4j;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Renders the plain Markdown of an article to sanitised HTML (ADR-054). It uses flexmark-java with the CommonMark
 * emulation profile, as the Torg markup pipeline does, but knows no Torg tokens, entity references, or censoring. The
 * OWASP sanitiser removes everything that the policy does not name, so the templates only receive safe HTML.
 *
 * <p><strong>Image references.</strong> A Markdown image whose URL has a scheme, for example
 * {@code ![Alt](image:<uuid>)}, is resolved by the {@link ArticleImageResolver}s to an image of the shared image
 * function (ADR-042) and rendered with the URL {@code <context path>/images/<uuid>}. Every other image, including an
 * external {@code https://} URL, and every reference that no resolver resolves, renders no image: its alternative text
 * stays as plain text, so the page shows no broken image and a reader's browser never contacts another server. The
 * sanitiser allows an {@code img} only with such a local image URL.</p>
 *
 * <p>The rendering depends on the {@link ArticleRenderContext}; the renderer keeps no cache. A cache of rendered
 * articles MUST include the context in its key.</p>
 */
@Slf4j
public class ArticleRenderer {
    private static final Pattern BULLET_POINT = Pattern.compile("^• ", Pattern.MULTILINE);
    /** The URL of an image of the shared image function below an optional context path. */
    private static final Pattern LOCAL_IMAGE = Pattern.compile(
            "(?:/(?!images/)[A-Za-z0-9._~-]++)*+/images/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    /**
     * A language tag after BCP 47 for the attribute {@code lang}: a language of two or three letters and up to eight
     * subtags of two to eight letters or digits, for example {@code de}, {@code en-GB}, or {@code sr-Latn}. The
     * quantifiers are bounded and possessive, so the matcher neither backtracks nor recurses per subtag. The same rule
     * lives in {@code TorgMarkupService of codex-domain}; the module rules forbid a shared constant, so both copies MUST stay identical.
     */
    private static final Pattern LANGUAGE_TAG = Pattern.compile("[A-Za-z]{2,3}+(?:-[A-Za-z0-9]{2,8}+){0,8}+");
    /** The longest accepted language tag; a longer value is dropped before the pattern sees it (BCP 47, 4.4.1). */
    private static final int LANGUAGE_TAG_MAX_LENGTH = 35;
    private static final PolicyFactory POLICY = new HtmlPolicyBuilder()
            .allowElements("p", "br", "hr", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "strong", "b", "em",
                    "i", "u", "s", "del", "sub", "sup", "pre", "code", "blockquote", "q", "div", "a", "span", "table",
                    "thead", "tbody", "tr", "td", "th")
            .allowUrlProtocols("https", "http", "mailto")
            .allowAttributes("href").onElements("a")
            .allowAttributes("title").onElements("a", "span")
            .allowAttributes("start").matching(Pattern.compile("[0-9]+")).onElements("ol")
            .allowAttributes("colspan").matching(Pattern.compile("[0-9]+")).onElements("td", "th")
            // A change of language inside the article (WCAG 3.1.2), for example <span lang="de">Danke</span>.
            .allowAttributes("lang").matching(ArticleRenderer::languageTag).onElements("span", "div", "p", "blockquote", "q")
            // Images only from the shared image function; an img without such a source is dropped entirely.
            .allowAttributes("src").matching(LOCAL_IMAGE).onElements("img")
            .allowAttributes("alt").onElements("img")
            .allowElements((name, attributes) -> attributes.contains("src") ? name : null, "img")
            .toFactory();

    private final Parser parser;
    private final HtmlRenderer renderer;
    private final List<ArticleImageResolver> resolvers;

    /** Creates the renderer without image resolvers: every image reference renders as its alternative text. */
    public ArticleRenderer() {
        this(List.of());
    }

    /**
     * Creates the renderer.
     *
     * @param resolvers the resolvers of the image references, in the order in which they are asked.
     */
    // Explicit constructor: the parser and renderer are built from their configuration, which Lombok cannot express.
    public ArticleRenderer(final List<ArticleImageResolver> resolvers) {
        var options = new MutableDataSet().setFrom(ParserEmulationProfile.COMMONMARK);
        this.parser = Parser.builder(options).build();
        this.renderer = HtmlRenderer.builder(options).build();
        this.resolvers = List.copyOf(resolvers);
    }

    /**
     * Renders Markdown to sanitised HTML without a context: no context path and no attributes.
     *
     * @param markdown the raw article text, may be {@code null}
     * @return the sanitised HTML, empty for a missing or empty text
     */
    public String render(final String markdown) {
        return render(markdown, ArticleRenderContext.EMPTY);
    }

    /**
     * Renders Markdown to sanitised HTML and resolves the image references with the context of the request.
     *
     * @param markdown the raw article text, may be {@code null}
     * @param context  the context of the request; {@code null} counts as {@link ArticleRenderContext#EMPTY}.
     * @return the sanitised HTML, empty for a missing or empty text
     */
    public String render(final String markdown, final ArticleRenderContext context) {
        if (markdown == null || markdown.isEmpty()) {
            return "";
        }
        String normalized = BULLET_POINT.matcher(markdown).replaceAll("- ");
        Document document = parser.parse(normalized);
        resolveImages(document, context == null ? ArticleRenderContext.EMPTY : context);
        return POLICY.sanitize(renderer.render(document));
    }

    private void resolveImages(final Document document, final ArticleRenderContext context) {
        List<Image> images = new ArrayList<>();
        new NodeVisitor(new VisitHandler<>(Image.class, images::add)).visit(document);
        for (Image image : images) {
            String url = image.getUrl().unescape();
            Optional<ArticleImage> found = ArticleImageReference.parse(url).flatMap(reference -> resolve(reference,
                    context));
            if (found.isPresent()) {
                image.setUrl(BasedSequence.of(context.contextPath() + ImageUrls.urlOf(found.get().id())));
                if (!image.hasChildren() && found.get().alt() != null && !found.get().alt().isBlank()) {
                    // The article gives no alternative text: the stored one of the image describes it.
                    image.appendChild(new Text(BasedSequence.of(found.get().alt())));
                }
            } else {
                log.debug("Image reference of an article not resolved; the alternative text stays. url={}", url);
                unwrap(image);
            }
        }
    }

    private Optional<ArticleImage> resolve(final ArticleImageReference reference, final ArticleRenderContext context) {
        return resolvers.stream()
                .filter(resolver -> resolver.supports(reference.scheme()))
                .map(resolver -> resolver.resolve(reference, context))
                .flatMap(Optional::stream)
                .findFirst();
    }

    /** Replaces the image by its alternative text, the children of the node. */
    private static void unwrap(final Image image) {
        Node child = image.getFirstChild();
        while (child != null) {
            Node next = child.getNext();
            image.insertBefore(child);
            child = next;
        }
        image.unlink();
    }

    /**
     * Keeps a valid language tag of the attribute {@code lang}.
     *
     * @param element   the element name
     * @param attribute the attribute name
     * @param value     the attribute value
     * @return the value if it is a language tag of at most {@value #LANGUAGE_TAG_MAX_LENGTH} characters, else
     *         {@code null}, which drops the attribute
     */
    private static String languageTag(final String element, final String attribute, final String value) {
        return value.length() <= LANGUAGE_TAG_MAX_LENGTH && LANGUAGE_TAG.matcher(value).matches() ? value : null;
    }
}
