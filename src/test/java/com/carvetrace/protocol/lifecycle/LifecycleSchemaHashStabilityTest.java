/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.lifecycle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HexFormat;
import org.junit.jupiter.api.Test;

/**
 * Schema-hash anti-regression pin for the lifecycle event messages that go into the signed chain. A
 * drift here means events already on customer chains become decode- orphans : the canonical
 * preimage stored the OLD hash, but the verifier loaded with the new proto computes the NEW hash
 * and can no longer decode the payload — chain integrity still holds, but human-readable audit
 * rendering breaks silently.
 *
 * <p>The constants below are the ground-truth values extracted from a running JVM on 2026-05-21
 * after the SERVICE_MODE TSA-hardening O1 proto change (qualification_oid added to {@code
 * TsaAnchor} in carve_report.proto — explicitly NOT to {@code ExternalTimeAnchor} in
 * lifecycle_event.proto, exactly to preserve the EXTERNAL_TIME_ANCHOR hash below).
 *
 * <p>If this test fails after a proto edit, EITHER :
 *
 * <ol>
 *   <li>The edit accidentally touched a message inside lifecycle_event.proto (or another proto
 *       whose descriptor reaches one of these messages) — STOP and audit which descriptor changed.
 *   <li>The protoc toolchain version changed and its canonical descriptor encoding differs — STOP,
 *       re-validate cross-impl byte-identity (Java↔Python via {@code
 *       carvetrace-sdk-python/tests/test_schema_hash_alignment.py}), then update both the Java
 *       constants here and the Python constants in {@code carvetrace_sdk/schema_hashes.py}.
 * </ol>
 *
 * <p>Silently updating the expected hex without investigating is a recipe for shipping orphan
 * events into customer chains.
 */
class LifecycleSchemaHashStabilityTest {

    private static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }

    @Test
    void ai_inference_schema_hash_is_stable() {
        // Re-pinned 2026-06-03 after the CARVETRACE.LLM.PARITY enrichment (2026-06-02) added
        // input_blob_hash / output_blob_hash / governing_policy_hash / decision_source to
        // AiInferenceEvent, rotating the descriptor SHA-256 from
        // 00902b99c6634bf573d1971923443d4699409b0e651f68459dd9eb974f09d494 (pre-LLM.PARITY)
        // to the value below. The Python sibling pin in carvetrace-sdk-python's
        // tests/test_schema_hash_alignment.py was updated in Piece 3 Phase 0 (carvetrace-
        // samples@520516c) ; this is the symmetric Java-side update. The historical rotation
        // already orphaned any pre-LLM.PARITY chains at the time of the proto edit — this
        // test reflects current truth, NOT an additional rotation.
        assertEquals(
                "2442b2d878721e9469657a56566b7d8262a5bea984de322e46e14b92bd49bf3a",
                hex(LifecycleSchemaHashes.AI_INFERENCE),
                "AiInferenceEvent schema_hash drifted — chain events written with the OLD hash"
                        + " would become decode-orphans. Did the .proto change?");
    }

    @Test
    void human_oversight_schema_hash_is_stable() {
        assertEquals(
                "c1b7abe5c79bd169d8ac747234d0b8dafc9bce9e266a89fd733b9f2d0914c531",
                hex(LifecycleSchemaHashes.HUMAN_OVERSIGHT),
                "HumanOversightEvent schema_hash drifted — see AI_INFERENCE test for the"
                        + " failure mode.");
    }

    @Test
    void external_time_anchor_schema_hash_is_stable() {
        // This is the O1-load-bearing pin. SERVICE_MODE TSA-hardening O1 added
        // qualification_oid to TsaAnchor (carve_report.proto) BUT NOT to
        // ExternalTimeAnchor (lifecycle_event.proto) — exactly to preserve this hash.
        // If this test fails after a future proto edit, qualification disclosure was
        // accidentally added to the chain-event message ; revert to keep
        // ExternalTimeAnchor schema-stable and put any new fields on TsaAnchor instead.
        assertEquals(
                "12f5a2be65726c0bab19019738c991757517ee01eb24b74dcd6f716101c9a6b0",
                hex(LifecycleSchemaHashes.EXTERNAL_TIME_ANCHOR),
                "ExternalTimeAnchor schema_hash drifted — existing TSA-anchored chain"
                        + " events would become decode-orphans. Did a field get added to"
                        + " ExternalTimeAnchor in lifecycle_event.proto?");
    }
}
