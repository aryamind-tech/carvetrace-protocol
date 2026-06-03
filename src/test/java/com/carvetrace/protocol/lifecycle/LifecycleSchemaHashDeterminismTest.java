/*
 * Copyright (c) 2026 Aryamind SARL
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.carvetrace.protocol.lifecycle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.carvetrace.protocol.ai.proto.AiInferenceEvent;
import com.carvetrace.protocol.ai.proto.AiSessionEvent;
import com.carvetrace.protocol.ai.proto.BiasMonitoringEvent;
import com.carvetrace.protocol.ai.proto.BiometricMatchEvent;
import com.carvetrace.protocol.ai.proto.DatasetReferenceEvent;
import com.carvetrace.protocol.ai.proto.HumanOversightEvent;
import com.carvetrace.protocol.evidence_ai.proto.InferenceEvent;
import com.carvetrace.protocol.evidence_ai.proto.ModelRegistrationEvent;
import com.carvetrace.protocol.lifecycle.proto.AggregationPartial;
import com.carvetrace.protocol.lifecycle.proto.ConsumerError;
import com.carvetrace.protocol.lifecycle.proto.ExternalTimeAnchor;
import com.carvetrace.protocol.lifecycle.proto.IndexEntry;
import com.carvetrace.protocol.lifecycle.proto.NodeCertRotated;
import com.carvetrace.protocol.lifecycle.proto.NodeTrustEstablished;
import com.carvetrace.protocol.lifecycle.proto.NodeTrustRevoked;
import com.carvetrace.protocol.lifecycle.proto.ProducerRegistered;
import com.carvetrace.protocol.lifecycle.proto.ReportEmittedEvent;
import com.carvetrace.protocol.lifecycle.proto.RetentionEnforcement;
import com.carvetrace.protocol.lifecycle.proto.RetentionPolicyDeclaration;
import com.carvetrace.protocol.lifecycle.proto.RetentionProof;
import com.carvetrace.protocol.lifecycle.proto.SegmentRotation;
import com.carvetrace.protocol.lifecycle.proto.SubjectKeyRevocation;
import com.google.protobuf.Descriptors.Descriptor;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * CARVETRACE.SCHEMA_INTEGRITY Phase 1 PRE-CHECK : prove the descriptor-derived schema hash is
 * idempotent and matches the init-time {@link LifecycleSchemaHashes} constant for every typed
 * lifecycle proto.
 *
 * <p>The Phase 1 integrity fix re-derives the schema hash from the packed payload's descriptor
 * at write time instead of trusting a caller-supplied 32-byte value. That swap is safe ONLY if
 * the runtime derivation produces the SAME 32 bytes the init-time constant carries — otherwise
 * existing chains (whose canonical preimage includes the OLD hash) would be unable to verify
 * under derived values, an effective orphaning.
 *
 * <p>This test asserts, for every typed proto referenced by {@link LifecycleSchemaHashes} :
 *
 * <ol>
 *   <li>Re-deriving via {@code SHA-256(descriptor.toProto().toByteArray())} on a fresh
 *       MessageDigest yields the same byte sequence as the static constant.
 *   <li>Two back-to-back re-derivations yield byte-identical results (intra-process
 *       determinism — a proto runtime that re-orders descriptor fields between calls would
 *       break Phase 1's contract).
 * </ol>
 *
 * <p>A red here halts Phase 1 enforcement rollout : derivation does not match the constants
 * and turning it on would silently break decoding of every existing chain. See
 * {@link LifecycleSchemaHashStabilityTest} for the historical pin against frozen hex values.
 */
class LifecycleSchemaHashDeterminismTest {

    /** All typed protos LifecycleSchemaHashes pins, paired with their static constant. */
    private static Map<String, ProtoUnderTest> typedProtos() {
        Map<String, ProtoUnderTest> out = new LinkedHashMap<>();
        out.put(
                "SEGMENT_ROTATION",
                new ProtoUnderTest(SegmentRotation.getDescriptor(), LifecycleSchemaHashes.SEGMENT_ROTATION));
        out.put(
                "AGGREGATION_PARTIAL",
                new ProtoUnderTest(
                        AggregationPartial.getDescriptor(),
                        LifecycleSchemaHashes.AGGREGATION_PARTIAL));
        out.put(
                "INDEX_ENTRY",
                new ProtoUnderTest(IndexEntry.getDescriptor(), LifecycleSchemaHashes.INDEX_ENTRY));
        out.put(
                "NODE_TRUST_ESTABLISHED",
                new ProtoUnderTest(
                        NodeTrustEstablished.getDescriptor(),
                        LifecycleSchemaHashes.NODE_TRUST_ESTABLISHED));
        out.put(
                "NODE_CERT_ROTATED",
                new ProtoUnderTest(
                        NodeCertRotated.getDescriptor(), LifecycleSchemaHashes.NODE_CERT_ROTATED));
        out.put(
                "NODE_TRUST_REVOKED",
                new ProtoUnderTest(
                        NodeTrustRevoked.getDescriptor(),
                        LifecycleSchemaHashes.NODE_TRUST_REVOKED));
        out.put(
                "PRODUCER_REGISTERED",
                new ProtoUnderTest(
                        ProducerRegistered.getDescriptor(),
                        LifecycleSchemaHashes.PRODUCER_REGISTERED));
        out.put(
                "CONSUMER_ERROR",
                new ProtoUnderTest(
                        ConsumerError.getDescriptor(), LifecycleSchemaHashes.CONSUMER_ERROR));
        out.put(
                "EXTERNAL_TIME_ANCHOR",
                new ProtoUnderTest(
                        ExternalTimeAnchor.getDescriptor(),
                        LifecycleSchemaHashes.EXTERNAL_TIME_ANCHOR));
        out.put(
                "MODEL_REGISTRATION",
                new ProtoUnderTest(
                        ModelRegistrationEvent.getDescriptor(),
                        LifecycleSchemaHashes.MODEL_REGISTRATION));
        out.put(
                "DATASET_REFERENCE",
                new ProtoUnderTest(
                        DatasetReferenceEvent.getDescriptor(),
                        LifecycleSchemaHashes.DATASET_REFERENCE));
        out.put(
                "BIAS_MONITORING",
                new ProtoUnderTest(
                        BiasMonitoringEvent.getDescriptor(),
                        LifecycleSchemaHashes.BIAS_MONITORING));
        out.put(
                "BIOMETRIC_MATCH",
                new ProtoUnderTest(
                        BiometricMatchEvent.getDescriptor(),
                        LifecycleSchemaHashes.BIOMETRIC_MATCH));
        out.put(
                "AI_SESSION_EVENT",
                new ProtoUnderTest(
                        AiSessionEvent.getDescriptor(), LifecycleSchemaHashes.AI_SESSION_EVENT));
        out.put(
                "AI_INFERENCE",
                new ProtoUnderTest(
                        AiInferenceEvent.getDescriptor(), LifecycleSchemaHashes.AI_INFERENCE));
        out.put(
                "HUMAN_OVERSIGHT",
                new ProtoUnderTest(
                        HumanOversightEvent.getDescriptor(),
                        LifecycleSchemaHashes.HUMAN_OVERSIGHT));
        out.put(
                "INFERENCE",
                new ProtoUnderTest(
                        InferenceEvent.getDescriptor(), LifecycleSchemaHashes.INFERENCE));
        out.put(
                "RETENTION_POLICY_DECLARATION",
                new ProtoUnderTest(
                        RetentionPolicyDeclaration.getDescriptor(),
                        LifecycleSchemaHashes.RETENTION_POLICY_DECLARATION));
        out.put(
                "RETENTION_ENFORCEMENT",
                new ProtoUnderTest(
                        RetentionEnforcement.getDescriptor(),
                        LifecycleSchemaHashes.RETENTION_ENFORCEMENT));
        out.put(
                "RETENTION_PROOF",
                new ProtoUnderTest(
                        RetentionProof.getDescriptor(), LifecycleSchemaHashes.RETENTION_PROOF));
        out.put(
                "SUBJECT_KEY_REVOCATION",
                new ProtoUnderTest(
                        SubjectKeyRevocation.getDescriptor(),
                        LifecycleSchemaHashes.SUBJECT_KEY_REVOCATION));
        out.put(
                "REPORT_EMITTED",
                new ProtoUnderTest(
                        ReportEmittedEvent.getDescriptor(),
                        LifecycleSchemaHashes.REPORT_EMITTED));
        return out;
    }

    @Test
    void runtime_derivation_matches_init_time_constant_for_every_typed_proto() throws Exception {
        Map<String, ProtoUnderTest> protos = typedProtos();
        for (Map.Entry<String, ProtoUnderTest> e : protos.entrySet()) {
            byte[] redrived = sha256OfDescriptor(e.getValue().descriptor);
            assertArrayEquals(
                    e.getValue().constant,
                    redrived,
                    () ->
                            "runtime-derived schema hash for "
                                    + e.getKey()
                                    + " DIFFERS from LifecycleSchemaHashes constant — Phase 1"
                                    + " enforcement would orphan existing chains. expected="
                                    + hex(e.getValue().constant)
                                    + " actual="
                                    + hex(redrived));
        }
        // Sanity : 22 typed protos.
        assertEquals(22, protos.size(), "typed-proto enumeration size guard");
    }

    @Test
    void back_to_back_derivations_are_byte_identical() throws Exception {
        for (Map.Entry<String, ProtoUnderTest> e : typedProtos().entrySet()) {
            byte[] first = sha256OfDescriptor(e.getValue().descriptor);
            byte[] second = sha256OfDescriptor(e.getValue().descriptor);
            assertArrayEquals(
                    first,
                    second,
                    () ->
                            "back-to-back derivations diverged for "
                                    + e.getKey()
                                    + " — proto descriptor serialization is non-deterministic in"
                                    + " this runtime ; Phase 1 enforcement is UNSAFE. first="
                                    + hex(first)
                                    + " second="
                                    + hex(second));
        }
    }

    private static byte[] sha256OfDescriptor(Descriptor d) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return md.digest(d.toProto().toByteArray());
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder(b.length * 2);
        for (byte x : b) s.append(String.format("%02x", x & 0xff));
        return s.toString();
    }

    private record ProtoUnderTest(Descriptor descriptor, byte[] constant) {}
}
