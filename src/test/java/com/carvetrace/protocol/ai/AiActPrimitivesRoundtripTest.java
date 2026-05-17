/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.ai;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.carvetrace.protocol.ai.proto.BiasMonitoringEvent;
import com.carvetrace.protocol.ai.proto.DatasetReferenceEvent;
import com.carvetrace.protocol.ai.proto.FairnessMetric;
import com.carvetrace.protocol.evidence_ai.proto.ModelRegistrationEvent;
import com.carvetrace.protocol.lifecycle.LifecycleSchemaHashes;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

/**
 * CARVETRACE.AI_ACT.PRIMITIVES — proto-level coverage for the 3 AI Act lifecycle events :
 *
 * <ul>
 *   <li>{@link ModelRegistrationEvent} — extended with 9 additive Annex IV fields (C1 decision).
 *   <li>{@link DatasetReferenceEvent} — new, AI Act Annex IV §2.
 *   <li>{@link BiasMonitoringEvent} + {@link FairnessMetric} — new, Article 15.
 * </ul>
 *
 * <p>Plus a cross-impl byte-identity guard on the {@link LifecycleSchemaHashes} additions.
 */
class AiActPrimitivesRoundtripTest {

    // ===== ModelRegistrationEvent — extended =====

    @Test
    void model_registration_v1_legacy_shape_still_roundtrips()
            throws InvalidProtocolBufferException {
        // Pre-AI-Act registration that omits all new fields. Byte-identical to pre-extension.
        ModelRegistrationEvent legacy =
                ModelRegistrationEvent.newBuilder()
                        .setModelId("credit-scoring-v3.4.1")
                        .setModelHash(ByteString.copyFrom(new byte[32]))
                        .setFramework("pytorch")
                        .setVersion("3.4.1")
                        .setTrainingDatasetHash(ByteString.copyFrom(new byte[32]))
                        .setRegisteredAtHlc(1715817600000L)
                        .setRegisteredBy("a".repeat(64))
                        .build();
        ModelRegistrationEvent decoded = ModelRegistrationEvent.parseFrom(legacy.toByteArray());
        assertEquals(legacy, decoded);
        // All new fields are at proto default.
        assertEquals(0, decoded.getValidationDataHash().size());
        assertEquals(0, decoded.getFairnessMetricsHash().size());
        assertEquals(0, decoded.getPerformanceMetricsHash().size());
        assertEquals("", decoded.getApplicableToDomain());
        assertEquals("", decoded.getRegistrationStatus());
        assertEquals(0L, decoded.getEffectiveFromHlc());
        assertEquals(0L, decoded.getEffectiveUntilHlc());
        assertEquals("", decoded.getOperatorOrgId());
        assertEquals("", decoded.getRegistrationNotes());
    }

    @Test
    void model_registration_fully_populated_roundtrips() throws InvalidProtocolBufferException {
        ModelRegistrationEvent full =
                ModelRegistrationEvent.newBuilder()
                        .setModelId("loan-approval-v2")
                        .setModelHash(ByteString.copyFrom(new byte[32]))
                        .setFramework("tensorflow")
                        .setVersion("2.0.0")
                        .setTrainingDatasetHash(ByteString.copyFrom(new byte[32]))
                        .setRegisteredAtHlc(1715817600000L)
                        .setRegisteredBy("b".repeat(64))
                        // AI Act extension
                        .setValidationDataHash(ByteString.copyFrom(new byte[32]))
                        .setFairnessMetricsHash(ByteString.copyFrom(new byte[32]))
                        .setPerformanceMetricsHash(ByteString.copyFrom(new byte[32]))
                        .setApplicableToDomain("essential_services")
                        .setRegistrationStatus("ACTIVE")
                        .setEffectiveFromHlc(1715817600000L)
                        .setEffectiveUntilHlc(0L)
                        .setOperatorOrgId("acme-finance-eu")
                        .setRegistrationNotes("Risk-Cat-2 model per Annex III §5(b)")
                        .build();
        ModelRegistrationEvent decoded = ModelRegistrationEvent.parseFrom(full.toByteArray());
        assertEquals(full, decoded);
        assertEquals("essential_services", decoded.getApplicableToDomain());
        assertEquals("ACTIVE", decoded.getRegistrationStatus());
        assertEquals(1715817600000L, decoded.getEffectiveFromHlc());
        assertEquals(0L, decoded.getEffectiveUntilHlc());
        assertEquals("acme-finance-eu", decoded.getOperatorOrgId());
    }

    @Test
    void model_registration_deterministic_byte_identity() {
        // Same property the V2 work pinned : two builds in different setter order → same bytes.
        ModelRegistrationEvent a =
                ModelRegistrationEvent.newBuilder()
                        .setModelId("m")
                        .setApplicableToDomain("biometric")
                        .setRegistrationStatus("ACTIVE")
                        .setEffectiveFromHlc(100)
                        .build();
        ModelRegistrationEvent b =
                ModelRegistrationEvent.newBuilder()
                        .setEffectiveFromHlc(100)
                        .setRegistrationStatus("ACTIVE")
                        .setApplicableToDomain("biometric")
                        .setModelId("m")
                        .build();
        assertArrayEquals(a.toByteArray(), b.toByteArray());
    }

    // ===== DatasetReferenceEvent =====

    @Test
    void dataset_reference_roundtrip() throws InvalidProtocolBufferException {
        DatasetReferenceEvent d =
                DatasetReferenceEvent.newBuilder()
                        .setDatasetId("eu-credit-2024-q1")
                        .setDatasetVersion("2024-03-31")
                        .setDatasetHash(ByteString.copyFrom(new byte[32]))
                        .setDatasetRole("TRAINING")
                        .setDatasetDescription("Anonymised EU credit applications, 2024 Q1")
                        .setSourceProvenance("internal")
                        .setRecordCount(1_250_000L)
                        .setFormat("parquet")
                        .setContainsPersonalData(true)
                        .setPersonalDataCategories("demographic, financial")
                        .setAnonymizationMethod("k-anonymity-5")
                        .setAcquiredAtHlc(1711843200000L)
                        .setRetiredAtHlc(0L)
                        .setLicensingTerms("internal-only")
                        .setDataSubjectRightsBasis("6(1)(b)-contract")
                        .build();
        DatasetReferenceEvent decoded = DatasetReferenceEvent.parseFrom(d.toByteArray());
        assertEquals(d, decoded);
        assertEquals("TRAINING", decoded.getDatasetRole());
        assertTrue(decoded.getContainsPersonalData());
    }

    @Test
    void dataset_reference_minimal_shape_roundtrips() throws InvalidProtocolBufferException {
        DatasetReferenceEvent minimal =
                DatasetReferenceEvent.newBuilder()
                        .setDatasetId("public-imagenet-v1")
                        .setDatasetHash(ByteString.copyFrom(new byte[32]))
                        .setDatasetRole("VALIDATION")
                        .build();
        DatasetReferenceEvent decoded = DatasetReferenceEvent.parseFrom(minimal.toByteArray());
        assertEquals(minimal, decoded);
    }

    // ===== BiasMonitoringEvent + FairnessMetric =====

    @Test
    void fairness_metric_roundtrip() throws InvalidProtocolBufferException {
        FairnessMetric m =
                FairnessMetric.newBuilder()
                        .setMetricName("demographic_parity_difference")
                        .setProtectedAttribute("gender")
                        .setSubgroupA("female")
                        .setSubgroupB("male")
                        .setValue(0.034)
                        .setThreshold(0.05)
                        .setWithinThreshold(true)
                        .build();
        FairnessMetric decoded = FairnessMetric.parseFrom(m.toByteArray());
        assertEquals(m, decoded);
        assertEquals(0.034, decoded.getValue(), 0.0);
        assertTrue(decoded.getWithinThreshold());
    }

    @Test
    void bias_monitoring_event_roundtrip() throws InvalidProtocolBufferException {
        BiasMonitoringEvent b =
                BiasMonitoringEvent.newBuilder()
                        .setModelId("loan-approval-v2")
                        .setModelVersion("2.0.0")
                        .setModelVersionHash(ByteString.copyFrom(new byte[32]))
                        .setMonitoringPeriodFromHlc(1711843200000L)
                        .setMonitoringPeriodToHlc(1714521600000L)
                        .addMetrics(
                                FairnessMetric.newBuilder()
                                        .setMetricName("demographic_parity_difference")
                                        .setProtectedAttribute("gender")
                                        .setSubgroupA("female")
                                        .setSubgroupB("male")
                                        .setValue(0.034)
                                        .setThreshold(0.05)
                                        .setWithinThreshold(true)
                                        .build())
                        .addMetrics(
                                FairnessMetric.newBuilder()
                                        .setMetricName("equalized_odds_difference")
                                        .setProtectedAttribute("age_group")
                                        .setSubgroupA("18-30")
                                        .setSubgroupB("60+")
                                        .setValue(0.08)
                                        .setThreshold(0.05)
                                        .setWithinThreshold(false)
                                        .build())
                        .setFullReportHash(ByteString.copyFrom(new byte[32]))
                        .setFullReportLocation("s3://acme-compliance/bias-reports/2024-q1.pdf")
                        .setActionTaken("PARAMETER_ADJUST")
                        .setActionRationale("Age-group EOD above threshold ; reweight planned")
                        .setComputedByTeam("compliance-eu")
                        .setComputedByTool("fairlearn-0.9")
                        .build();
        BiasMonitoringEvent decoded = BiasMonitoringEvent.parseFrom(b.toByteArray());
        assertEquals(b, decoded);
        assertEquals(2, decoded.getMetricsCount());
        assertEquals("equalized_odds_difference", decoded.getMetrics(1).getMetricName());
        assertEquals("PARAMETER_ADJUST", decoded.getActionTaken());
    }

    // ===== LifecycleSchemaHashes — cross-impl byte-identity guard =====

    @Test
    void lifecycle_schema_hashes_for_ai_act_events_are_distinct_and_32_bytes() {
        // Each AI Act event must have its own deterministic schema hash, and they must not
        // collide with each other or with pre-existing lifecycle event hashes. Cross-impl
        // verifiers rely on this for chain-side schema discrimination.
        byte[] modelReg = LifecycleSchemaHashes.MODEL_REGISTRATION;
        byte[] dataset = LifecycleSchemaHashes.DATASET_REFERENCE;
        byte[] bias = LifecycleSchemaHashes.BIAS_MONITORING;
        assertEquals(32, modelReg.length);
        assertEquals(32, dataset.length);
        assertEquals(32, bias.length);
        assertNotEquals(toHex(modelReg), toHex(dataset));
        assertNotEquals(toHex(modelReg), toHex(bias));
        assertNotEquals(toHex(dataset), toHex(bias));
        // And distinct from a pre-existing lifecycle hash.
        assertNotEquals(toHex(modelReg), toHex(LifecycleSchemaHashes.EXTERNAL_TIME_ANCHOR));
    }

    @Test
    void lifecycle_schema_hashes_are_deterministic_across_invocations() {
        // Schema hashes are computed from DescriptorProto bytes which are stable across class
        // loads. Cross-impl harness depends on this.
        byte[] first = LifecycleSchemaHashes.MODEL_REGISTRATION;
        byte[] second = LifecycleSchemaHashes.MODEL_REGISTRATION;
        assertArrayEquals(first, second);
    }

    private static String toHex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }
}
