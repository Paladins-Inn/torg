/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.contract;

import com.networknt.schema.*;
import com.networknt.schema.Error;
import com.networknt.schema.dialect.Dialects;
import io.swagger.v3.core.util.Yaml;
import io.swagger.v3.oas.models.OpenAPI;
import org.springframework.util.InvalidMimeTypeException;
import org.springframework.util.MimeType;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates recorded HTTP exchanges against a hand-written OpenAPI 3.0 contract (feature 005, ADR-006).
 *
 * <p>It replaces {@code swagger-request-validator}, whose swagger-core 2.x (Jackson 2) can not share the classpath
 * with springdoc's swagger-core 3 (ADR-039). The specification is read twice: as the swagger {@link OpenAPI} model
 * for structural assertions in the tests and as a JSON tree whose schemas are evaluated with the OpenAPI 3.0 dialect
 * of the networknt JSON Schema validator (including {@code nullable} and asserted {@code format}s).</p>
 *
 * <p>Checked for responses: path template and operation, documented status (exact, range such as {@code 4XX} or
 * {@code default}), required and documented response headers, media type and JSON body. Checked for requests:
 * path, query and header parameters, security requirements of type HTTP bearer, required request body, media type
 * and JSON body. Every method returns the list of violations; an empty list means the exchange conforms.</p>
 */
public final class OpenApiContract {

    /** Upper bound for chained local {@code $ref}s, so a reference cycle can not loop forever. */
    private static final int MAX_REF_HOPS = 16;
    private static final String BASE = "https://contract.invalid/openapi.json";
    private static final Pattern TEMPLATE_PARAMETER = Pattern.compile("\\{([^}/]+)}");
    private static final Set<String> METHODS = Set.of("get", "put", "post", "delete", "options", "head", "patch", "trace");
    private static final Set<String> IGNORED_HEADER_PARAMETERS = Set.of("accept", "content-type", "authorization");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JsonNode document;
    private final OpenAPI openApi;
    private final SchemaRegistry registry;
    private final Map<String, Schema> schemas = new ConcurrentHashMap<>();
    private final Map<String, String> aliases = new LinkedHashMap<>();

    // Explicit constructor: the schema registry is built from the document, and the module has no Lombok.
    private OpenApiContract(final JsonNode document, final OpenAPI openApi) {
        this.document = document;
        this.openApi = openApi;
        // Every "schema" member (parameters, headers, media types) is copied to /x-contract/s<n> of the registered
        // document: simple fragments, while "#/components/..." references still resolve against the whole document.
        ObjectNode registered = (ObjectNode) document.deepCopy();
        ObjectNode copies = registered.putObject("x-contract");
        collectSchemas(document, "", copies);
        String json = JSON.writeValueAsString(registered);
        this.registry = SchemaRegistry.withDefaultDialect(Dialects.getOpenApi30(), builder -> builder
                .schemas(Map.of(BASE, json))
                .schemaRegistryConfig(SchemaRegistryConfig.builder().formatAssertionsEnabled(true).locale(Locale.ENGLISH).build()));
    }

    /**
     * Reads an OpenAPI 3.0 specification in YAML or JSON.
     *
     * @param specification the specification file
     * @return the contract
     */
    public static OpenApiContract load(final Path specification) {
        try {
            String source = Files.readString(specification);
            return new OpenApiContract(YAMLMapper.builder().build().readTree(source), Yaml.mapper().readValue(source, OpenAPI.class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** @return the swagger model of the specification for structural assertions */
    public OpenAPI openApi() {
        return openApi;
    }

    /**
     * Structural checks that replace the former parser messages: OpenAPI 3.0 version, info, paths, operations
     * with responses, declared path parameters and resolvable local references.
     *
     * @return the structural problems; empty if the specification is usable
     */
    public List<String> problems() {
        List<String> problems = new ArrayList<>();
        if (!document.path("openapi").asString("").startsWith("3.0.")) {
            problems.add("openapi: expected a 3.0.x specification but got '" + document.path("openapi").asString("") + "'");
        }
        if (document.path("info").path("title").asString("").isBlank() || document.path("info").path("version").asString("").isBlank()) {
            problems.add("info: title and version are required");
        }
        if (!document.path("paths").isObject()) {
            problems.add("paths: object is required");
        }
        for (Map.Entry<String, JsonNode> path : document.path("paths").properties()) {
            List<String> templated = templateParameters(path.getKey());
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                if (!METHODS.contains(operation.getKey())) {
                    continue;
                }
                String where = operation.getKey().toUpperCase(Locale.ROOT) + " " + path.getKey();
                if (operation.getValue().path("responses").size() == 0) {
                    problems.add(where + ": at least one response is required");
                }
                Set<String> declared = parameters(path.getValue(), operation.getValue()).stream()
                        .filter(parameter -> "path".equals(parameter.path("in").asString("")))
                        .map(parameter -> parameter.path("name").asString(""))
                        .collect(java.util.stream.Collectors.toSet());
                for (String name : templated) {
                    if (!declared.contains(name)) {
                        problems.add(where + ": path parameter '" + name + "' is not declared");
                    }
                }
            }
        }
        collectBrokenReferences(document, "", problems);
        return problems;
    }

    /**
     * Validates a response.
     *
     * @param path     the request path (a query string is ignored)
     * @param method   the HTTP method
     * @param response the recorded response
     * @return the violations
     */
    public List<String> validateResponse(final String path, final String method, final ContractResponse response) {
        List<String> violations = new ArrayList<>();
        String where = "[response] " + method + " " + path + " " + response.status() + ": ";
        Optional<Match> match = match(path, method, where, violations);
        if (match.isEmpty()) {
            return violations;
        }
        Optional<String> responsePointer = responsePointer(match.get(), response.status());
        if (responsePointer.isEmpty()) {
            violations.add(where + "status " + response.status() + " is not documented");
            return violations;
        }
        String pointer = resolvePointer(responsePointer.get());
        JsonNode definition = document.at(pointer);

        for (Map.Entry<String, JsonNode> header : definition.path("headers").properties()) {
            String headerPointer = resolvePointer(pointer + "/headers/" + escape(header.getKey()));
            JsonNode headerDefinition = document.at(headerPointer);
            Optional<String> value = first(response.headers(), header.getKey());
            if (value.isEmpty()) {
                if (headerDefinition.path("required").asBoolean(false)) {
                    violations.add(where + "required header '" + header.getKey() + "' is missing");
                }
            } else if (headerDefinition.has("schema")) {
                validateValue(headerPointer + "/schema", headerDefinition.path("schema"), List.of(value.get()),
                        where + "header '" + header.getKey() + "'", violations);
            }
        }
        validateBody(pointer, definition, response.contentType(), response.body(), true, where, violations);
        return violations;
    }

    /**
     * Validates a request.
     *
     * @param request the recorded request
     * @return the violations
     */
    public List<String> validateRequest(final ContractRequest request) {
        List<String> violations = new ArrayList<>();
        String where = "[request] " + request.method() + " " + request.path() + ": ";
        Optional<Match> match = match(request.path(), request.method(), where, violations);
        if (match.isEmpty()) {
            return violations;
        }
        Match found = match.get();
        for (ParameterRef parameter : parameterRefs(found)) {
            JsonNode definition = document.at(parameter.pointer());
            String name = definition.path("name").asString("");
            String in = definition.path("in").asString("");
            List<String> values = switch (in) {
                case "path" -> Optional.ofNullable(found.pathValues().get(name)).map(List::of).orElse(List.of());
                case "query" -> Optional.ofNullable(request.query().get(name)).map(List::of).orElse(List.of());
                case "header" -> IGNORED_HEADER_PARAMETERS.contains(name.toLowerCase(Locale.ROOT))
                        ? List.of() : first(request.headers(), name).map(List::of).orElse(List.of());
                default -> List.of();
            };
            if (values.isEmpty()) {
                if (definition.path("required").asBoolean(false) && !IGNORED_HEADER_PARAMETERS.contains(name.toLowerCase(Locale.ROOT))) {
                    violations.add(where + in + " parameter '" + name + "' is required");
                }
            } else if (definition.has("schema")) {
                validateValue(parameter.pointer() + "/schema", definition.path("schema"), values,
                        where + in + " parameter '" + name + "'", violations);
            }
        }
        validateSecurity(found, request, where, violations);

        JsonNode operation = document.at(found.operationPointer());
        if (operation.has("requestBody")) {
            String bodyPointer = resolvePointer(found.operationPointer() + "/requestBody");
            JsonNode definition = document.at(bodyPointer);
            boolean present = request.body() != null && !request.body().isEmpty();
            if (!present && definition.path("required").asBoolean(false)) {
                violations.add(where + "request body is required");
            } else {
                validateBody(bodyPointer, definition, request.contentType(), request.body(), false, where, violations);
            }
        } else if (request.body() != null && !request.body().isEmpty()) {
            violations.add(where + "no request body is documented");
        }
        return violations;
    }

    private void validateSecurity(final Match match, final ContractRequest request, final String where,
                                  final List<String> violations) {
        JsonNode operation = document.at(match.operationPointer());
        JsonNode requirements = operation.has("security") ? operation.path("security") : document.path("security");
        if (!requirements.isArray() || requirements.size() == 0) {
            return;
        }
        Optional<String> authorization = first(request.headers(), "Authorization");
        for (JsonNode requirement : requirements.values()) {
            boolean satisfied = true;
            for (String scheme : requirement.propertyNames()) {
                JsonNode definition = document.path("components").path("securitySchemes").path(scheme);
                if ("http".equals(definition.path("type").asString(""))) {
                    String prefix = definition.path("scheme").asString("").toLowerCase(Locale.ROOT) + " ";
                    satisfied &= authorization.map(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix)).orElse(false);
                } else if ("apiKey".equals(definition.path("type").asString("")) && "header".equals(definition.path("in").asString(""))) {
                    satisfied &= first(request.headers(), definition.path("name").asString("")).isPresent();
                }
            }
            if (satisfied) {
                return;
            }
        }
        violations.add(where + "no documented security requirement is satisfied");
    }

    private void validateBody(final String pointer, final JsonNode definition, final String contentType, final String body,
                              final boolean response, final String where, final List<String> violations) {
        boolean present = body != null && !body.isEmpty();
        JsonNode content = definition.path("content");
        if (content.size() == 0) {
            if (present && response) {
                violations.add(where + "no response body is documented but one was sent");
            }
            return;
        }
        if (!present) {
            if (response) {
                violations.add(where + "response body is missing");
            }
            return;
        }
        if (contentType == null || contentType.isBlank()) {
            violations.add(where + "Content-Type is missing for a body");
            return;
        }
        Optional<String> mediaType = mediaType(content.propertyNames(), contentType);
        if (mediaType.isEmpty()) {
            violations.add(where + "media type '" + contentType + "' is not documented, expected one of " + content.propertyNames());
            return;
        }
        JsonNode media = content.path(mediaType.get());
        if (!media.has("schema") || !isJson(mediaType.get())) {
            return;
        }
        JsonNode instance;
        try {
            instance = JSON.readTree(body);
        } catch (JacksonException e) {
            violations.add(where + "body is not valid JSON: " + e.getOriginalMessage());
            return;
        }
        String schemaPointer = pointer + "/content/" + escape(mediaType.get()) + "/schema";
        for (Error error : schema(schemaPointer, media.path("schema")).validate(instance)) {
            violations.add(where + "body " + error);
        }
    }

    private void validateValue(final String schemaPointer, final JsonNode schemaNode, final List<String> values,
                               final String where, final List<String> violations) {
        JsonNode resolved = schemaNode.has("$ref") ? document.at(refPointer(schemaNode.path("$ref").asString(""))) : schemaNode;
        JsonNode instance;
        if ("array".equals(resolved.path("type").asString(""))) {
            ArrayNode array = JsonNodeFactory.instance.arrayNode();
            JsonNode items = resolved.path("items").has("$ref")
                    ? document.at(refPointer(resolved.path("items").path("$ref").asString(""))) : resolved.path("items");
            values.stream().flatMap(value -> List.of(value.split(",", -1)).stream())
                    .forEach(value -> array.add(coerce(items, value)));
            instance = array;
        } else {
            instance = coerce(resolved, values.getFirst());
        }
        for (Error error : schema(schemaPointer, schemaNode).validate(instance)) {
            violations.add(where + " " + error);
        }
    }

    private static JsonNode coerce(final JsonNode schema, final String value) {
        String type = schema.path("type").asString("");
        try {
            return switch (type) {
                case "integer" -> JsonNodeFactory.instance.numberNode(new java.math.BigInteger(value));
                case "number" -> JsonNodeFactory.instance.numberNode(new BigDecimal(value));
                case "boolean" -> "true".equals(value) || "false".equals(value)
                        ? JsonNodeFactory.instance.booleanNode(Boolean.parseBoolean(value))
                        : JsonNodeFactory.instance.stringNode(value);
                default -> JsonNodeFactory.instance.stringNode(value);
            };
        } catch (NumberFormatException e) {
            return JsonNodeFactory.instance.stringNode(value);
        }
    }

    private Schema schema(final String pointer, final JsonNode node) {
        String alias = aliases.get(pointer);
        if (alias == null) {
            throw new IllegalStateException("no schema registered at " + pointer);
        }
        // Loaded by IRI so that the lexical root is the whole specification and "#/components/..." references resolve.
        return schemas.computeIfAbsent(pointer, key -> registry.getSchema(SchemaLocation.of(BASE + "#/x-contract/" + alias)));
    }

    private void collectSchemas(final JsonNode node, final String pointer, final ObjectNode copies) {
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> child : node.properties()) {
                String childPointer = pointer + "/" + escape(child.getKey());
                if ("schema".equals(child.getKey()) && child.getValue().isObject()) {
                    String alias = "s" + aliases.size();
                    aliases.put(childPointer, alias);
                    copies.set(alias, child.getValue().deepCopy());
                }
                collectSchemas(child.getValue(), childPointer, copies);
            }
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                collectSchemas(node.get(i), pointer + "/" + i, copies);
            }
        }
    }

    private Optional<Match> match(final String rawPath, final String method, final String where, final List<String> violations) {
        String path = rawPath.contains("?") ? rawPath.substring(0, rawPath.indexOf('?')) : rawPath;
        String[] segments = path.split("/", -1);
        Match best = null;
        int bestLiterals = -1;
        for (String template : document.path("paths").propertyNames()) {
            String[] templateSegments = template.split("/", -1);
            if (templateSegments.length != segments.length) {
                continue;
            }
            Map<String, String> values = new LinkedHashMap<>();
            int literals = 0;
            boolean matches = true;
            for (int i = 0; i < segments.length && matches; i++) {
                Matcher parameter = TEMPLATE_PARAMETER.matcher(templateSegments[i]);
                if (parameter.matches()) {
                    matches = !segments[i].isEmpty();
                    values.put(parameter.group(1), java.net.URLDecoder.decode(segments[i], StandardCharsets.UTF_8));
                } else {
                    matches = templateSegments[i].equals(segments[i]);
                    literals++;
                }
            }
            if (matches && literals > bestLiterals) {
                best = new Match(template, null, values);
                bestLiterals = literals;
            }
        }
        if (best == null) {
            violations.add(where + "no documented path matches");
            return Optional.empty();
        }
        String operation = method.toLowerCase(Locale.ROOT);
        if (!document.path("paths").path(best.template()).has(operation)) {
            violations.add(where + "method is not documented for " + best.template());
            return Optional.empty();
        }
        return Optional.of(new Match(best.template(), "/paths/" + escape(best.template()) + "/" + operation, best.pathValues()));
    }

    private Optional<String> responsePointer(final Match match, final int status) {
        JsonNode responses = document.at(match.operationPointer()).path("responses");
        String base = match.operationPointer() + "/responses/";
        String exact = Integer.toString(status);
        if (responses.has(exact)) {
            return Optional.of(base + exact);
        }
        String range = exact.charAt(0) + "XX";
        for (String key : responses.propertyNames()) {
            if (key.equalsIgnoreCase(range)) {
                return Optional.of(base + key);
            }
        }
        return responses.has("default") ? Optional.of(base + "default") : Optional.empty();
    }

    private List<ParameterRef> parameterRefs(final Match match) {
        Map<String, ParameterRef> byKey = new LinkedHashMap<>();
        String pathPointer = "/paths/" + escape(match.template());
        for (String owner : List.of(pathPointer, match.operationPointer())) {
            JsonNode list = document.at(owner).path("parameters");
            for (int i = 0; i < list.size(); i++) {
                String pointer = resolvePointer(owner + "/parameters/" + i);
                JsonNode definition = document.at(pointer);
                byKey.put(definition.path("in").asString("") + ":" + definition.path("name").asString(""), new ParameterRef(pointer));
            }
        }
        return List.copyOf(byKey.values());
    }

    private List<JsonNode> parameters(final JsonNode pathItem, final JsonNode operation) {
        List<JsonNode> result = new ArrayList<>();
        for (JsonNode owner : List.of(pathItem, operation)) {
            for (JsonNode parameter : owner.path("parameters").values()) {
                result.add(parameter.has("$ref") ? document.at(refPointer(parameter.path("$ref").asString(""))) : parameter);
            }
        }
        return result;
    }

    /** Follows local {@code $ref}s (parameters, responses, request bodies, headers) to the defining node. */
    private String resolvePointer(final String pointer) {
        String current = pointer;
        for (int hops = 0; hops < MAX_REF_HOPS; hops++) {
            JsonNode node = document.at(current);
            if (!node.has("$ref")) {
                return current;
            }
            current = refPointer(node.path("$ref").asString(""));
        }
        throw new IllegalStateException("reference cycle at " + pointer);
    }

    private static String refPointer(final String ref) {
        if (!ref.startsWith("#")) {
            throw new IllegalArgumentException("only local references are supported: " + ref);
        }
        return ref.substring(1);
    }

    private void collectBrokenReferences(final JsonNode node, final String pointer, final List<String> problems) {
        if (node.isObject()) {
            JsonNode ref = node.get("$ref");
            if (ref != null && ref.isString()) {
                String value = ref.asString();
                if (!value.startsWith("#") || document.at(value.substring(1)).isMissingNode()) {
                    problems.add(pointer + ": unresolvable reference " + value);
                }
            }
            for (Map.Entry<String, JsonNode> child : node.properties()) {
                collectBrokenReferences(child.getValue(), pointer + "/" + escape(child.getKey()), problems);
            }
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                collectBrokenReferences(node.get(i), pointer + "/" + i, problems);
            }
        }
    }

    private static Optional<String> mediaType(final Collection<String> documented, final String actual) {
        MimeType actualType;
        try {
            actualType = MimeType.valueOf(actual);
        } catch (InvalidMimeTypeException e) {
            return Optional.empty();
        }
        for (String candidate : documented) {
            if (MimeType.valueOf(candidate).equalsTypeAndSubtype(actualType)) {
                return Optional.of(candidate);
            }
        }
        return documented.stream().filter(candidate -> MimeType.valueOf(candidate).isCompatibleWith(actualType)).findFirst();
    }

    private static boolean isJson(final String mediaType) {
        MimeType type = MimeType.valueOf(mediaType);
        return "json".equals(type.getSubtype()) || type.getSubtype().endsWith("+json");
    }

    private static Optional<String> first(final Map<String, List<String>> headers, final String name) {
        return headers.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name) && !entry.getValue().isEmpty())
                .map(entry -> entry.getValue().getFirst())
                .findFirst();
    }

    private static List<String> templateParameters(final String template) {
        List<String> names = new ArrayList<>();
        Matcher matcher = TEMPLATE_PARAMETER.matcher(template);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private static String escape(final String token) {
        return token.replace("~", "~0").replace("/", "~1");
    }

    private record Match(String template, String operationPointer, Map<String, String> pathValues) {
    }

    private record ParameterRef(String pointer) {
    }

    /**
     * A recorded request.
     *
     * @param method      HTTP method
     * @param path        request path without query string
     * @param query       query parameters
     * @param headers     request headers
     * @param contentType content type of the body, may be {@code null}
     * @param body        body, may be {@code null}
     */
    public record ContractRequest(String method, String path, Map<String, String> query, Map<String, List<String>> headers,
                                  String contentType, String body) {

        /**
         * @param method HTTP method
         * @param path   request path
         * @return a builder
         */
        public static Builder builder(final String method, final String path) {
            return new Builder(method, path);
        }

        /** Builder of a {@link ContractRequest}. */
        public static final class Builder {
            private final String method;
            private final String path;
            private final Map<String, String> query = new LinkedHashMap<>();
            private final Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            private String contentType;
            private String body;

            // Explicit constructor: nested helper with computed state; the module has no Lombok.
            private Builder(final String method, final String path) {
                this.method = method;
                this.path = path;
            }

            /** @return this builder with the header added */
            public Builder header(final String name, final String... values) {
                headers.computeIfAbsent(name, key -> new ArrayList<>()).addAll(List.of(values));
                return this;
            }

            /** @return this builder with the query parameter set */
            public Builder queryParam(final String name, final String value) {
                query.put(name, value);
                return this;
            }

            /** @return this builder with the content type set */
            public Builder contentType(final String value) {
                contentType = value;
                return header("Content-Type", value);
            }

            /** @return this builder with the body set */
            public Builder body(final String value) {
                body = value;
                return this;
            }

            /** @return the request */
            public ContractRequest build() {
                return new ContractRequest(method, path, Map.copyOf(query), Map.copyOf(headers), contentType, body);
            }
        }
    }

    /**
     * A recorded response.
     *
     * @param status      HTTP status
     * @param contentType content type, may be {@code null}
     * @param body        body, may be {@code null}
     * @param headers     response headers
     */
    public record ContractResponse(int status, String contentType, String body, Map<String, List<String>> headers) {

        /**
         * @param status HTTP status
         * @return a builder
         */
        public static Builder status(final int status) {
            return new Builder(status);
        }

        /** Builder of a {@link ContractResponse}. */
        public static final class Builder {
            private final int status;
            private final Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            private String contentType;
            private String body;

            // Explicit constructor: nested helper with computed state; the module has no Lombok.
            private Builder(final int status) {
                this.status = status;
            }

            /** @return this builder with the content type set */
            public Builder contentType(final String value) {
                contentType = value;
                return this;
            }

            /** @return this builder with the body set */
            public Builder body(final String value) {
                body = value;
                return this;
            }

            /** @return this builder with the header added */
            public Builder header(final String name, final String... values) {
                headers.computeIfAbsent(name, key -> new ArrayList<>()).addAll(List.of(values));
                return this;
            }

            /** @return the response */
            public ContractResponse build() {
                return new ContractResponse(status, contentType, body, Map.copyOf(headers));
            }
        }
    }
}
