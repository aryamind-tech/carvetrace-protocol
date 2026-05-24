/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.pii;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Static registry of proto fields marked as carrying personal data ("PII"). Loaded from {@code
 * pii-fields.properties} on the classpath (packaged in the carvetrace-protocol jar). Used by
 * producer-side SDKs to refuse silent writes of clear-text PII into the immutable chain — see the
 * file docstring and {@code feedback_audit_then_commit.md} on the B-fail-loud positioning.
 *
 * <p>The registry lives outside the proto descriptor on purpose : adding a FieldOption inside the
 * .proto would mutate the {@code DescriptorProto} bytes and drift the {@code schema_hash} routed at
 * decode-time, orphaning every event already on a customer chain. See {@code
 * LifecycleSchemaHashStabilityTest} for the constraint.
 *
 * <p>Drift guard : {@code PiiFieldRegistryDriftTest} scans every .proto in {@code
 * carvetrace-protocol/src/main/proto} for {@code // @PII} markers and asserts the loaded registry
 * matches.
 */
public final class PiiFieldRegistry {

    /** Default classpath location, packaged in the carvetrace-protocol jar. */
    public static final String DEFAULT_RESOURCE = "/pii-fields.properties";

    private final Map<String, Set<String>> piiFieldsByMessage;

    private PiiFieldRegistry(Map<String, Set<String>> piiFieldsByMessage) {
        this.piiFieldsByMessage = Collections.unmodifiableMap(piiFieldsByMessage);
    }

    /**
     * Loads the default registry from the classpath. Returns a registry instance even when the
     * resource is missing (empty registry) — that way a downstream consumer that has not yet
     * shipped the resource fails open rather than crashing on classpath misconfiguration.
     *
     * <p>Threading : the returned registry is immutable and safe to share across threads.
     */
    public static PiiFieldRegistry loadDefault() {
        try (InputStream in = PiiFieldRegistry.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (in == null) {
                return new PiiFieldRegistry(Collections.emptyMap());
            }
            Properties props = new Properties();
            props.load(in);
            Map<String, Set<String>> parsed = new LinkedHashMap<>();
            for (String messageName : props.stringPropertyNames()) {
                String csv = props.getProperty(messageName, "").trim();
                if (csv.isEmpty()) {
                    continue;
                }
                Set<String> fields = new LinkedHashSet<>();
                for (String field : csv.split(",")) {
                    String trimmed = field.trim();
                    if (!trimmed.isEmpty()) {
                        fields.add(trimmed);
                    }
                }
                if (!fields.isEmpty()) {
                    parsed.put(messageName.trim(), Collections.unmodifiableSet(fields));
                }
            }
            return new PiiFieldRegistry(parsed);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to load PII field registry from " + DEFAULT_RESOURCE, e);
        }
    }

    /** Test-only constructor for synthetic registries. */
    public static PiiFieldRegistry of(Map<String, Set<String>> fieldsByMessage) {
        Map<String, Set<String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> e : fieldsByMessage.entrySet()) {
            copy.put(e.getKey(), Collections.unmodifiableSet(new LinkedHashSet<>(e.getValue())));
        }
        return new PiiFieldRegistry(copy);
    }

    /**
     * @return the set of PII-marked field names for the given fully-qualified proto message name,
     *     or an empty set when no fields are registered (the message is PII-clean).
     */
    public Set<String> piiFieldsOf(String fullyQualifiedMessageName) {
        return piiFieldsByMessage.getOrDefault(fullyQualifiedMessageName, Collections.emptySet());
    }

    /**
     * @return {@code true} when the given message has at least one registered PII field.
     */
    public boolean hasPii(String fullyQualifiedMessageName) {
        return !piiFieldsOf(fullyQualifiedMessageName).isEmpty();
    }

    /**
     * @return an immutable view of the full registry — fully-qualified message name to fields.
     */
    public Map<String, Set<String>> all() {
        return piiFieldsByMessage;
    }
}
