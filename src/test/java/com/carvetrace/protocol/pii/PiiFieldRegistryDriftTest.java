/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.pii;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Drift guard between {@code pii-fields.properties} and the {@code // @PII} comment markers carried
 * by the .proto sources. Two writes that should always agree :
 *
 * <ol>
 *   <li>The .proto carries a {@code // @PII} comment on a field — the human-readable marker that a
 *       code reviewer notices.
 *   <li>The properties file lists that field under its message's fully-qualified name — the
 *       machine-readable form the producer SDKs consume at write-time.
 * </ol>
 *
 * If either side moves without the other, this test fails. That keeps the registry honest without
 * paying the schema_hash cost a real proto FieldOption would incur.
 *
 * <p>Scope : scans every .proto in {@code src/main/proto}. Field markers are recognized on the
 * trailing comment of a field line, e.g. {@code string reviewer_id = 2; // @PII}. The package
 * declaration of each .proto is used to build the fully-qualified message name.
 */
class PiiFieldRegistryDriftTest {

    // Examples we MUST match :
    //   string reviewer_id               = 2;  // @PII
    //   string input_data_reference  = 3;  // @PII — pseudonymize before write
    //   string subject_pseudonym     = 7;  // already pseudonymized // @PII
    // Examples we MUST NOT match :
    //   // @PII pseudonymize ...   (doc comment, no field declaration)
    //   string foo = 1;            (no PII marker)
    private static final Pattern FIELD_LINE =
            Pattern.compile(
                    "^\\s*(?:repeated\\s+)?[A-Za-z0-9_.]+\\s+([a-z_][a-z0-9_]*)\\s*=\\s*\\d+"
                            + "\\s*(?:\\[[^\\]]*\\])?\\s*;.*?//.*@PII.*$");

    private static final Pattern MESSAGE_LINE =
            Pattern.compile("^\\s*message\\s+([A-Za-z0-9_]+)\\s*\\{");
    private static final Pattern PACKAGE_LINE =
            Pattern.compile("^\\s*package\\s+([a-zA-Z0-9_.]+)\\s*;");

    @Test
    void registry_matches_proto_annotations() throws IOException {
        Path protoRoot = Paths.get("src", "main", "proto").toAbsolutePath();
        assertThat(protoRoot).as("proto source root").exists().isDirectory();

        Map<String, Set<String>> fromProtos = scanProtoFiles(protoRoot);
        Map<String, Set<String>> fromRegistry = PiiFieldRegistry.loadDefault().all();

        assertThat(fromRegistry)
                .as(
                        "pii-fields.properties drifted from .proto // @PII markers. "
                                + "Either : (a) you added a // @PII comment but forgot to list the field"
                                + " in pii-fields.properties, or (b) you listed a field that has no //"
                                + " @PII marker on the proto side. Restore both sides in lock-step.")
                .isEqualTo(fromProtos);
    }

    private static Map<String, Set<String>> scanProtoFiles(Path protoRoot) throws IOException {
        Map<String, Set<String>> piiByMessage = new LinkedHashMap<>();
        try (Stream<Path> protos = Files.walk(protoRoot)) {
            for (Path proto :
                    (Iterable<Path>)
                            protos.filter(p -> p.toString().endsWith(".proto"))::iterator) {
                scanOneProto(proto, piiByMessage);
            }
        }
        return piiByMessage;
    }

    private static void scanOneProto(Path proto, Map<String, Set<String>> piiByMessage)
            throws IOException {
        List<String> lines = Files.readAllLines(proto);
        String packageName = null;
        // Track nested message braces so a nested PII marker still routes to the OUTER message
        // when the spec is structured that way. The .proto files in this project keep PII on
        // top-level messages so the tracker is conservative (top-level only).
        String currentMessage = null;
        int braceDepth = 0;
        for (String rawLine : lines) {
            String line = rawLine;
            Matcher pkgM = PACKAGE_LINE.matcher(line);
            if (pkgM.find()) {
                packageName = pkgM.group(1);
                continue;
            }
            Matcher msgM = MESSAGE_LINE.matcher(line);
            if (msgM.find()) {
                if (braceDepth == 0) {
                    currentMessage = msgM.group(1);
                }
                braceDepth++;
                continue;
            }
            // Track braces (very rough — we only care about exit of top-level message).
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '{') {
                    braceDepth++;
                } else if (c == '}') {
                    braceDepth--;
                    if (braceDepth == 0) {
                        currentMessage = null;
                    }
                }
            }
            if (currentMessage == null || packageName == null) {
                continue;
            }
            Matcher fieldM = FIELD_LINE.matcher(line);
            if (fieldM.find()) {
                String fieldName = fieldM.group(1);
                String fqn = packageName + "." + currentMessage;
                piiByMessage.computeIfAbsent(fqn, k -> new LinkedHashSet<>()).add(fieldName);
            }
        }
    }
}
