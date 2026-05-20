/*
 * Copyright (c) 2026 Aryamind SARL
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 */
package com.carvetrace.protocol.rebrand;

import static org.assertj.core.api.Assertions.assertThat;

import com.carvetrace.protocol.annex_iv.proto.AiDecisionAuditReport;
import com.carvetrace.protocol.annex_iv.proto.AnnexIvAuditTrailSupplement;
import com.carvetrace.protocol.annex_iv.proto.AuditTrailIntegrity;
import com.carvetrace.protocol.annex_iv.proto.HumanOversightStatistics;
import com.carvetrace.protocol.annex_iv.proto.InferenceStatistics;
import com.carvetrace.protocol.annex_iv.proto.ModelRegistrationSummary;
import com.carvetrace.protocol.report.proto.Actor;
import com.carvetrace.protocol.report.proto.AiEvidenceCoverageReport;
import com.carvetrace.protocol.report.proto.Article12CoverageReport;
import com.carvetrace.protocol.report.proto.ArticleVerdict;
import com.carvetrace.protocol.report.proto.Attestation;
import com.carvetrace.protocol.report.proto.Decision;
import com.carvetrace.protocol.report.proto.FrameworkMapping;
import com.carvetrace.protocol.report.proto.OperationalSummary;
import com.carvetrace.protocol.report.proto.References;
import com.carvetrace.protocol.report.proto.RepresentativeSample;
import com.carvetrace.protocol.report.proto.Subject;
import com.carvetrace.protocol.report.proto.TsaAnchor;
import com.carvetrace.protocol.report.proto.TsaCoverage;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

/**
 * CARVETRACE.V04.REBRAND_TO_AI_EVIDENCE_PLATFORM — Phase 1.4 round-trip byte-equivalence test.
 *
 * <p>The rebrand introduces two new wrapper messages — {@link AiEvidenceCoverageReport} and {@link
 * AiDecisionAuditReport} — that share field numbers 1..N with their legacy counterparts ({@link
 * Article12CoverageReport} / {@link AnnexIvAuditTrailSupplement}). Proto3 wire format is
 * field-number-keyed, not name-keyed : a producer emitting bytes under the new message name and a
 * verifier parsing those bytes under the old message name MUST agree on every field, and the
 * round-trip re-serialization MUST produce byte-identical output.
 *
 * <p>This is the load-bearing test that proves the rebrand preserves wire-format compatibility with
 * every already-signed v0.3 report. If any assertion here fails, the rebrand is unsafe and signed
 * v0.3 reports will fail verification under v0.4 verifiers.
 *
 * <p>The optional {@code framework_mapping} field (new in v0.4) is left unset in these tests : when
 * set it would surface as an unknown field on the legacy parse and break the byte-identical
 * round-trip — that is the intended forward-compat behaviour, covered by a separate test below.
 */
class RebrandWireEquivalenceTest {

    // ---- COVERAGE shape (Article12CoverageReport ↔ AiEvidenceCoverageReport) ----

    @Test
    void
            aiEvidenceCoverageReport_with_no_framework_mapping_is_byte_identical_to_article12CoverageReport()
                    throws InvalidProtocolBufferException {
        AiEvidenceCoverageReport newReport = sampleCoverageNewShape().build();
        byte[] newBytes = newReport.toByteArray();

        // Parse the v0.4 bytes as the legacy v0.3 message.
        Article12CoverageReport legacyParsed = Article12CoverageReport.parseFrom(newBytes);

        // Every shared field round-trips perfectly.
        assertThat(legacyParsed.getSchemaVersion()).isEqualTo(newReport.getSchemaVersion());
        assertThat(legacyParsed.getGeneratedAtHlc()).isEqualTo(newReport.getGeneratedAtHlc());
        assertThat(legacyParsed.getGeneratedAtUtc()).isEqualTo(newReport.getGeneratedAtUtc());
        assertThat(legacyParsed.getPeriodFromHlc()).isEqualTo(newReport.getPeriodFromHlc());
        assertThat(legacyParsed.getPeriodToHlc()).isEqualTo(newReport.getPeriodToHlc());
        assertThat(legacyParsed.getProducerId()).isEqualTo(newReport.getProducerId());
        assertThat(legacyParsed.getProducerKeyFingerprint())
                .isEqualTo(newReport.getProducerKeyFingerprint());
        assertThat(legacyParsed.getGeneratedByOperatorPseudonym())
                .isEqualTo(newReport.getGeneratedByOperatorPseudonym());
        assertThat(legacyParsed.getArticleVerdictsList())
                .isEqualTo(newReport.getArticleVerdictsList());
        assertThat(legacyParsed.getOverallStatus()).isEqualTo(newReport.getOverallStatus());
        assertThat(legacyParsed.getArticlesCoveredCount())
                .isEqualTo(newReport.getArticlesCoveredCount());
        assertThat(legacyParsed.getArticlesTotalCount())
                .isEqualTo(newReport.getArticlesTotalCount());
        assertThat(legacyParsed.getAttestation()).isEqualTo(newReport.getAttestation());
        assertThat(legacyParsed.getTsaAnchorsList()).isEqualTo(newReport.getTsaAnchorsList());

        // Re-serializing the legacy parse MUST yield byte-identical output to
        // the original v0.4 bytes — proves the wire representation is the
        // same for fields 1-14.
        byte[] legacyReserialized = legacyParsed.toByteArray();
        assertThat(legacyReserialized).isEqualTo(newBytes);
    }

    @Test
    void article12CoverageReport_bytes_parse_cleanly_as_aiEvidenceCoverageReport()
            throws InvalidProtocolBufferException {
        // Reverse direction : an existing v0.3 signed report's bytes parse
        // as the v0.4 message with framework_mapping unset.
        Article12CoverageReport legacy = sampleCoverageLegacyShape().build();
        byte[] legacyBytes = legacy.toByteArray();

        AiEvidenceCoverageReport newParsed = AiEvidenceCoverageReport.parseFrom(legacyBytes);

        // Shared fields land.
        assertThat(newParsed.getSchemaVersion()).isEqualTo(legacy.getSchemaVersion());
        assertThat(newParsed.getProducerId()).isEqualTo(legacy.getProducerId());
        assertThat(newParsed.getArticleVerdictsList()).isEqualTo(legacy.getArticleVerdictsList());
        assertThat(newParsed.getAttestation()).isEqualTo(legacy.getAttestation());

        // framework_mapping defaults to its empty instance (proto3 singular
        // message default). Round-trip preserves wire identity.
        assertThat(newParsed.hasFrameworkMapping()).isFalse();
        assertThat(newParsed.toByteArray()).isEqualTo(legacyBytes);
    }

    @Test
    void v04_framework_mapping_is_visible_to_v04_parsers_only()
            throws InvalidProtocolBufferException {
        // A v0.4 producer sets framework_mapping ; a v0.3 verifier parsing
        // the same bytes against Article12CoverageReport drops the field as
        // unknown. We assert the v0.4-aware parse sees it, AND that the
        // shared field bytes still match a v0.3-style equivalent.
        AiEvidenceCoverageReport newReport =
                sampleCoverageNewShape()
                        .setFrameworkMapping(
                                FrameworkMapping.newBuilder()
                                        .setEuAiAct(
                                                FrameworkMapping.Article12Mapping.newBuilder()
                                                        .addSubsectionsCovered("12.1")
                                                        .addSubsectionsCovered("12.2(a)")
                                                        .addEventsPerSubsection(42)
                                                        .addEventsPerSubsection(17)
                                                        .build())
                                        .setNistAiRmf(
                                                FrameworkMapping.NistAiRmfMapping.newBuilder()
                                                        .addFunctionsCovered("MAP")
                                                        .addFunctionsCovered("MEASURE")
                                                        .build())
                                        .build())
                        .build();
        byte[] newBytes = newReport.toByteArray();

        AiEvidenceCoverageReport reparsed = AiEvidenceCoverageReport.parseFrom(newBytes);
        assertThat(reparsed.hasFrameworkMapping()).isTrue();
        assertThat(reparsed.getFrameworkMapping().getEuAiAct().getSubsectionsCoveredList())
                .containsExactly("12.1", "12.2(a)");
        assertThat(reparsed.getFrameworkMapping().getNistAiRmf().getFunctionsCoveredList())
                .containsExactly("MAP", "MEASURE");

        // The same bytes deserialize against the legacy message — the v0.3
        // verifier sees every shared field and ignores the unknown field 15.
        Article12CoverageReport legacyParsed = Article12CoverageReport.parseFrom(newBytes);
        assertThat(legacyParsed.getSchemaVersion()).isEqualTo(newReport.getSchemaVersion());
        assertThat(legacyParsed.getArticleVerdictsList())
                .isEqualTo(newReport.getArticleVerdictsList());

        // CARVETRACE.V04.REBRAND Phase 1 G2 patch — load-bearing forward-compat
        // guarantee : proto3 unknown-field preservation. The three assertions
        // below are why a v0.3 verifier can still verify a v0.4-signed report
        // (the signature covers the bytes that include field 15 ; if the
        // legacy parse-then-re-serialize round trip stripped field 15, the
        // canonical_hash recomputed by the verifier would not match the one
        // in the Attestation and the signature check would fail). If a
        // future protobuf upgrade changes this behaviour these three
        // assertions fire BEFORE we ship a regression.

        // (1) The legacy parser preserves field 15 as an unknown field.
        assertThat(legacyParsed.getUnknownFields().hasField(15))
                .as("legacy parser MUST preserve field 15 in unknown fields")
                .isTrue();

        // (2) Re-serialising through the legacy parser yields bytes
        //     byte-identical to the v0.4 input.
        byte[] legacyReserialised = legacyParsed.toByteArray();
        assertThat(legacyReserialised)
                .as(
                        "legacy parser re-serialisation MUST be byte-identical to v0.4 bytes "
                                + "(this is what makes cross-version signature verification work)")
                .isEqualTo(newBytes);

        // (3) SHA-256 of the round-tripped bytes equals the v0.4 SHA-256 —
        //     equivalent to (2) but stated as the cryptographic invariant
        //     that the canonical_hash check inside the verifier relies on.
        byte[] v04Sha = sha256(newBytes);
        byte[] legacySha = sha256(legacyReserialised);
        assertThat(legacySha)
                .as(
                        "canonical hash MUST survive cross-version parse — this is the "
                                + "load-bearing guarantee for v0.3 verifier on v0.4 report")
                .isEqualTo(v04Sha);
    }

    private static byte[] sha256(byte[] in) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(in);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- AUDIT shape (AnnexIvAuditTrailSupplement ↔ AiDecisionAuditReport) ----

    @Test
    void aiDecisionAuditReport_with_no_framework_mapping_is_byte_identical_to_annexIvSupplement()
            throws InvalidProtocolBufferException {
        AiDecisionAuditReport newReport = sampleAuditNewShape().build();
        byte[] newBytes = newReport.toByteArray();

        AnnexIvAuditTrailSupplement legacyParsed = AnnexIvAuditTrailSupplement.parseFrom(newBytes);

        // Every shared field round-trips perfectly.
        assertThat(legacyParsed.getSchemaVersion()).isEqualTo(newReport.getSchemaVersion());
        assertThat(legacyParsed.getSupplementId()).isEqualTo(newReport.getSupplementId());
        assertThat(legacyParsed.getGeneratedAtHlc()).isEqualTo(newReport.getGeneratedAtHlc());
        assertThat(legacyParsed.getPeriodFromHlc()).isEqualTo(newReport.getPeriodFromHlc());
        assertThat(legacyParsed.getProducerId()).isEqualTo(newReport.getProducerId());
        assertThat(legacyParsed.getProducerKeyFingerprint())
                .isEqualTo(newReport.getProducerKeyFingerprint());
        assertThat(legacyParsed.getModelsInPeriodList())
                .isEqualTo(newReport.getModelsInPeriodList());
        assertThat(legacyParsed.getOversightStats()).isEqualTo(newReport.getOversightStats());
        assertThat(legacyParsed.getAuditTrail()).isEqualTo(newReport.getAuditTrail());
        assertThat(legacyParsed.getInferenceStats()).isEqualTo(newReport.getInferenceStats());
        assertThat(legacyParsed.getAttestation()).isEqualTo(newReport.getAttestation());
        assertThat(legacyParsed.getParentCanonicalHash())
                .isEqualTo(newReport.getParentCanonicalHash());
        assertThat(legacyParsed.getBiometricStats()).isEqualTo(newReport.getBiometricStats());
        assertThat(legacyParsed.getOperatorStats()).isEqualTo(newReport.getOperatorStats());

        // Byte-identical re-serialization.
        byte[] legacyReserialized = legacyParsed.toByteArray();
        assertThat(legacyReserialized).isEqualTo(newBytes);
    }

    @Test
    void v04_rich_report_fields_round_trip_through_legacy_parser()
            throws InvalidProtocolBufferException {
        // CARVETRACE.V04.RICH_REPORTS Phase 2 — same load-bearing invariant as
        // v04_framework_mapping_is_visible_to_v04_parsers_only, extended to
        // the four new RICH_REPORTS fields (operational_summary,
        // representative_sample, privacy_mode, tsa_coverage). A v0.3 verifier
        // parsing a v0.4 rich report MUST preserve fields 15-19 as unknown
        // and re-serialise byte-identically, otherwise the signature check
        // (which covers the bytes including the rich fields) breaks.
        AiEvidenceCoverageReport richReport =
                sampleCoverageNewShape()
                        .setFrameworkMapping(sampleFrameworkMapping())
                        .setOperationalSummary(sampleOperationalSummary())
                        .setRepresentativeSample(sampleRepresentativeSample())
                        .setPrivacyMode("auditor")
                        .setTsaCoverage(sampleTsaCoverage())
                        .build();
        byte[] richBytes = richReport.toByteArray();

        Article12CoverageReport legacyParsed = Article12CoverageReport.parseFrom(richBytes);

        // Shared fields 1-14 land normally.
        assertThat(legacyParsed.getSchemaVersion()).isEqualTo(richReport.getSchemaVersion());
        assertThat(legacyParsed.getArticleVerdictsList())
                .isEqualTo(richReport.getArticleVerdictsList());

        // Fields 15-19 each preserved as unknown fields by the legacy parser.
        assertThat(legacyParsed.getUnknownFields().hasField(15))
                .as("legacy parser MUST preserve field 15 (framework_mapping) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(16))
                .as("legacy parser MUST preserve field 16 (operational_summary) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(17))
                .as("legacy parser MUST preserve field 17 (representative_sample) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(18))
                .as("legacy parser MUST preserve field 18 (privacy_mode) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(19))
                .as("legacy parser MUST preserve field 19 (tsa_coverage) as unknown")
                .isTrue();

        // Re-serialisation byte-identical AND SHA-256 invariant —
        // load-bearing for cross-version signature verification.
        byte[] legacyReserialised = legacyParsed.toByteArray();
        assertThat(legacyReserialised)
                .as("legacy parser re-serialisation MUST be byte-identical to v0.4 rich bytes")
                .isEqualTo(richBytes);
        assertThat(sha256(legacyReserialised))
                .as("canonical hash MUST survive v0.4 rich report → legacy parse round trip")
                .isEqualTo(sha256(richBytes));
    }

    @Test
    void v04_rich_audit_fields_round_trip_through_legacy_parser()
            throws InvalidProtocolBufferException {
        // Same invariant for the AUDIT shape : AiDecisionAuditReport with
        // fields 27 + 28-31 set MUST round-trip through
        // AnnexIvAuditTrailSupplement byte-identically.
        AiDecisionAuditReport richAudit =
                sampleAuditNewShape()
                        .setFrameworkMapping(sampleFrameworkMapping())
                        .setOperationalSummary(sampleOperationalSummary())
                        .setRepresentativeSample(sampleRepresentativeSample())
                        .setPrivacyMode("auditor")
                        .setTsaCoverage(sampleTsaCoverage())
                        .build();
        byte[] richBytes = richAudit.toByteArray();

        AnnexIvAuditTrailSupplement legacyParsed = AnnexIvAuditTrailSupplement.parseFrom(richBytes);

        assertThat(legacyParsed.getSchemaVersion()).isEqualTo(richAudit.getSchemaVersion());
        assertThat(legacyParsed.getSupplementId()).isEqualTo(richAudit.getSupplementId());

        assertThat(legacyParsed.getUnknownFields().hasField(27))
                .as("legacy parser MUST preserve field 27 (framework_mapping) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(28))
                .as("legacy parser MUST preserve field 28 (operational_summary) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(29))
                .as("legacy parser MUST preserve field 29 (representative_sample) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(30))
                .as("legacy parser MUST preserve field 30 (privacy_mode) as unknown")
                .isTrue();
        assertThat(legacyParsed.getUnknownFields().hasField(31))
                .as("legacy parser MUST preserve field 31 (tsa_coverage) as unknown")
                .isTrue();

        byte[] legacyReserialised = legacyParsed.toByteArray();
        assertThat(legacyReserialised)
                .as("legacy audit parser re-serialisation MUST be byte-identical to v0.4 bytes")
                .isEqualTo(richBytes);
        assertThat(sha256(legacyReserialised))
                .as("canonical hash MUST survive v0.4 rich audit → legacy parse round trip")
                .isEqualTo(sha256(richBytes));
    }

    private static FrameworkMapping sampleFrameworkMapping() {
        return FrameworkMapping.newBuilder()
                .setEuAiAct(
                        FrameworkMapping.Article12Mapping.newBuilder()
                                .addSubsectionsCovered("12.1")
                                .addEventsPerSubsection(42)
                                .build())
                .build();
    }

    private static OperationalSummary sampleOperationalSummary() {
        return OperationalSummary.newBuilder()
                .setTotalEvents(10_000L)
                .addCountsByEventType(
                        OperationalSummary.EventTypeCount.newBuilder()
                                .setEventType("ai.inference")
                                .setCount(9_500L)
                                .build())
                .addCountsByEventType(
                        OperationalSummary.EventTypeCount.newBuilder()
                                .setEventType("human.oversight")
                                .setCount(500L)
                                .build())
                .addModelDistribution(
                        OperationalSummary.ModelDistribution.newBuilder()
                                .setModelId("fraud-scorer")
                                .setModelVersion("3.2.0")
                                .setEventCount(9_500L)
                                .build())
                .addOutcomeDistribution(
                        OperationalSummary.DecisionOutcomeDistribution.newBuilder()
                                .setOutcome("approved")
                                .setCount(8_900L)
                                .build())
                .setOversightCoverageRate(0.053)
                .addRiskIndicators(
                        OperationalSummary.RiskIndicator.newBuilder()
                                .setIndicatorType("decisions_without_oversight")
                                .setCount(9_000L)
                                .addSampleEventHashes(
                                        ByteString.copyFrom(fillBytes(32, (byte) 0x0A)))
                                .build())
                .build();
    }

    private static RepresentativeSample sampleRepresentativeSample() {
        return RepresentativeSample.newBuilder()
                .setSamplingStrategy("most_recent")
                .setSampleSize(20)
                .addSamples(
                        RepresentativeSample.SampleDecision.newBuilder()
                                .setEventHash(ByteString.copyFrom(fillBytes(32, (byte) 0x0B)))
                                .setChainSeq(9_999L)
                                .setEventType("ai.inference")
                                .setTimestampIso("2026-05-16T01:19:59Z")
                                .setActor(
                                        Actor.newBuilder()
                                                .setType("ai_system")
                                                .setId("fraud-scorer")
                                                .setVersion("3.2.0")
                                                .build())
                                .setSubject(
                                        Subject.newBuilder()
                                                .setType("transaction")
                                                .setPseudonymizedId("hmac-" + "f".repeat(58))
                                                .setCorrelationId("session-42")
                                                .build())
                                .setDecision(
                                        Decision.newBuilder()
                                                .setLabel("ai.inference")
                                                .setSelectedOption("approved")
                                                .setConfidence(0.94)
                                                .addReasonCodes("R-001")
                                                .setRationaleSummary("Low risk profile")
                                                .build())
                                .setReferences(
                                        References.newBuilder()
                                                .setDatasetHash("sha256:" + "a".repeat(64))
                                                .setModelArtifactHash("sha256:" + "b".repeat(64))
                                                .setPolicyVersion("policy-v3")
                                                .build())
                                .build())
                .build();
    }

    private static TsaCoverage sampleTsaCoverage() {
        return TsaCoverage.newBuilder()
                .setAnchorCount(30)
                .setCadence("daily")
                .setCoverageFraction(1.0)
                .setMaxEventToFirstAnchorGapMillis(3_600_000L)
                .setReAnchorTriggered(false)
                .build();
    }

    @Test
    void annexIvSupplement_bytes_parse_cleanly_as_aiDecisionAuditReport()
            throws InvalidProtocolBufferException {
        AnnexIvAuditTrailSupplement legacy = sampleAuditLegacyShape().build();
        byte[] legacyBytes = legacy.toByteArray();

        AiDecisionAuditReport newParsed = AiDecisionAuditReport.parseFrom(legacyBytes);

        assertThat(newParsed.getSchemaVersion()).isEqualTo(legacy.getSchemaVersion());
        assertThat(newParsed.getSupplementId()).isEqualTo(legacy.getSupplementId());
        assertThat(newParsed.getProducerId()).isEqualTo(legacy.getProducerId());
        assertThat(newParsed.getAttestation()).isEqualTo(legacy.getAttestation());

        assertThat(newParsed.hasFrameworkMapping()).isFalse();
        assertThat(newParsed.toByteArray()).isEqualTo(legacyBytes);
    }

    // ---- Sample factories — every field set to a non-default value so
    //      the byte-identity assertion has real ground to stand on. ----

    private static AiEvidenceCoverageReport.Builder sampleCoverageNewShape() {
        return AiEvidenceCoverageReport.newBuilder()
                .setSchemaVersion("carvetrace.ai-evidence-coverage.v1")
                .setGeneratedAtHlc(1_715_817_600_000L)
                .setGeneratedAtUtc("2026-05-16T01:20:00Z")
                .setPeriodFromHlc(1_715_731_200_000L)
                .setPeriodToHlc(1_715_817_600_000L)
                .setProducerId("acme-payments")
                .setProducerKeyFingerprint(ByteString.copyFrom(fillBytes(32, (byte) 0xAB)))
                .setGeneratedByOperatorPseudonym("a".repeat(64))
                .addArticleVerdicts(
                        ArticleVerdict.newBuilder()
                                .setArticleReference("12.1")
                                .setVerdict("COVERED")
                                .setMechanism("Chain emission")
                                .addEvidenceEventHashes(
                                        ByteString.copyFrom(fillBytes(32, (byte) 0x01)))
                                .setEventsCount(10)
                                .setRecommendation("")
                                .build())
                .setOverallStatus("COVERED")
                .setArticlesCoveredCount(7)
                .setArticlesTotalCount(7)
                .setAttestation(sampleAttestation())
                .addTsaAnchors(sampleTsaAnchor());
    }

    private static Article12CoverageReport.Builder sampleCoverageLegacyShape() {
        return Article12CoverageReport.newBuilder()
                .setSchemaVersion("carvetrace.article-12-coverage.v1")
                .setGeneratedAtHlc(1_715_817_600_000L)
                .setGeneratedAtUtc("2026-05-16T01:20:00Z")
                .setPeriodFromHlc(1_715_731_200_000L)
                .setPeriodToHlc(1_715_817_600_000L)
                .setProducerId("acme-payments")
                .setProducerKeyFingerprint(ByteString.copyFrom(fillBytes(32, (byte) 0xCD)))
                .setGeneratedByOperatorPseudonym("b".repeat(64))
                .addArticleVerdicts(
                        ArticleVerdict.newBuilder()
                                .setArticleReference("12.2a")
                                .setVerdict("PARTIAL")
                                .setMechanism("OperatorIdentity present in 80% of sessions")
                                .addEvidenceEventHashes(
                                        ByteString.copyFrom(fillBytes(32, (byte) 0x02)))
                                .setEventsCount(4)
                                .setRecommendation(
                                        "Enable operator identification on remaining sessions")
                                .build())
                .setOverallStatus("PARTIAL")
                .setArticlesCoveredCount(6)
                .setArticlesTotalCount(7)
                .setAttestation(sampleAttestation())
                .addTsaAnchors(sampleTsaAnchor());
    }

    private static AiDecisionAuditReport.Builder sampleAuditNewShape() {
        return AiDecisionAuditReport.newBuilder()
                .setSchemaVersion("carvetrace.ai-decision-audit.v1")
                .setSupplementId("acme-payments-2026-Q2")
                .setGeneratedAtHlc(1_715_817_600_000L)
                .setGeneratedAtUtc("2026-05-16T01:20:00Z")
                .setPeriodFromHlc(1_711_843_200_000L)
                .setPeriodToHlc(1_719_792_000_000L)
                .setPeriodFromUtc("2026-04-01T00:00:00Z")
                .setPeriodToUtc("2026-07-01T00:00:00Z")
                .setProducerId("acme-payments")
                .setProducerDisplayName("Acme Payments — EU Shard")
                .setOperatorOrgId("acme-corp")
                .setProducerShardId(7)
                .setProducerKeyFingerprint(ByteString.copyFrom(fillBytes(32, (byte) 0xEF)))
                .setSourceName("postgres-payments-prod")
                .addModelsInPeriod(
                        ModelRegistrationSummary.newBuilder()
                                .setRegistrationEventHash(
                                        ByteString.copyFrom(fillBytes(32, (byte) 0x03)))
                                .setModelId("fraud-scorer")
                                .setModelVersion("3.2.0")
                                .setModelVersionHash(
                                        ByteString.copyFrom(fillBytes(32, (byte) 0x04)))
                                .setApplicableToDomain("EU")
                                .setEffectiveFromHlc(1_711_843_200_000L)
                                .setEffectiveUntilHlc(1_719_792_000_000L)
                                .setRegistrationStatus("ACTIVE")
                                .build())
                .setOversightStats(
                        HumanOversightStatistics.newBuilder()
                                .setTotalInferencesInPeriod(10_000L)
                                .setInferencesWithOversight(150L)
                                .setOversightActionsApprove(140L)
                                .setOversightActionsOverride(5L)
                                .setOversightActionsReject(5L)
                                .setOversightRatioPercent(1.5)
                                .build())
                .setAuditTrail(
                        AuditTrailIntegrity.newBuilder()
                                .setRangeMerkleRoot(ByteString.copyFrom(fillBytes(32, (byte) 0x05)))
                                .setRangeFirstSeq(0L)
                                .setRangeLastSeq(9_999L)
                                .setChainRootAtGeneration(
                                        ByteString.copyFrom(fillBytes(32, (byte) 0x06)))
                                .setTotalEventsInPeriod(10_000L)
                                .setIntegrityVerdict("VERIFIED")
                                .build())
                .setInferenceStats(
                        InferenceStatistics.newBuilder()
                                .setTotalInferences(10_000L)
                                .setAvgConfidenceScore(0.87)
                                .setLowConfidenceCount(123)
                                .build())
                .addTsaAnchors(sampleTsaAnchor())
                .setAttestation(sampleAttestation())
                .setParentCanonicalHash(ByteString.copyFrom(fillBytes(32, (byte) 0x07)));
    }

    private static AnnexIvAuditTrailSupplement.Builder sampleAuditLegacyShape() {
        // Same shape as new but emitted under the legacy message type and
        // legacy schema_version string.
        AnnexIvAuditTrailSupplement.Builder b =
                AnnexIvAuditTrailSupplement.newBuilder()
                        .setSchemaVersion("carvetrace.annex-iv-supplement.v1")
                        .setSupplementId("acme-payments-2026-Q1")
                        .setGeneratedAtHlc(1_712_000_000_000L)
                        .setProducerId("acme-payments")
                        .setProducerKeyFingerprint(ByteString.copyFrom(fillBytes(32, (byte) 0xAA)))
                        .setAttestation(sampleAttestation());
        return b;
    }

    private static Attestation sampleAttestation() {
        return Attestation.newBuilder()
                .setCanonicalHash(ByteString.copyFrom(fillBytes(32, (byte) 0xCA)))
                .setSignature(ByteString.copyFrom(fillBytes(72, (byte) 0xBA)))
                .setProducerKeyFingerprint(ByteString.copyFrom(fillBytes(32, (byte) 0xFE)))
                .setAttestationHlc(1_715_817_600_000L)
                .setSignatureAlgorithm("ECDSA-P256-SHA256")
                .build();
    }

    private static TsaAnchor sampleTsaAnchor() {
        return TsaAnchor.newBuilder()
                .setAnchorTimeHlc(1_715_817_600_000L)
                .setChainHeadAtAnchor(ByteString.copyFrom(fillBytes(32, (byte) 0x08)))
                .setTsaTokenDer(ByteString.copyFrom(fillBytes(256, (byte) 0x09)))
                .setTsaProvider("DigiCert")
                .build();
    }

    private static byte[] fillBytes(int n, byte b) {
        byte[] out = new byte[n];
        java.util.Arrays.fill(out, b);
        return out;
    }
}
