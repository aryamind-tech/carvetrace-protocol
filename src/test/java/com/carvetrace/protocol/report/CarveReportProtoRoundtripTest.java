/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.report;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.carvetrace.protocol.report.proto.Anomaly;
import com.carvetrace.protocol.report.proto.Article12Coverage;
import com.carvetrace.protocol.report.proto.Attestation;
import com.carvetrace.protocol.report.proto.CanonicalReport;
import com.carvetrace.protocol.report.proto.EventManifestEntry;
import com.carvetrace.protocol.report.proto.FieldDiff;
import com.carvetrace.protocol.report.proto.HumanOversightReference;
import com.carvetrace.protocol.report.proto.Methodology;
import com.carvetrace.protocol.report.proto.TsaAnchor;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

class CarveReportProtoRoundtripTest {

    @Test
    void canonical_report_roundtrip() throws InvalidProtocolBufferException {
        CanonicalReport original =
                CanonicalReport.newBuilder()
                        .setSchemaVersion("carvetrace.report.v1")
                        .setGeneratedAtHlc(1715817600000L)
                        .setVerdict(CanonicalReport.Verdict.VERIFIED)
                        .setCarveDataSource("/var/lib/carvetrace/payments")
                        .setExternalSource("jdbc:postgresql://db/payments")
                        .setSourceType("jdbc")
                        .setPeriodFromHlc(1715731200000L)
                        .setPeriodToHlc(1715817600000L)
                        .setEventsCount(1000L)
                        .setSourceRowsCount(1000L)
                        .setMatchedCount(1000L)
                        .setChainRoot(ByteString.copyFrom(new byte[32]))
                        .setProducerKeyFingerprint(ByteString.copyFrom(new byte[32]))
                        .build();
        byte[] bytes = original.toByteArray();
        CanonicalReport decoded = CanonicalReport.parseFrom(bytes);
        assertEquals(original, decoded);
        assertEquals(CanonicalReport.Verdict.VERIFIED, decoded.getVerdict());
        assertEquals(1000L, decoded.getMatchedCount());
    }

    @Test
    void anomaly_with_field_diffs_roundtrip() throws InvalidProtocolBufferException {
        Anomaly a =
                Anomaly.newBuilder()
                        .setType(Anomaly.Type.TAMPERING)
                        .setTxId("tx-456")
                        .setCarvePayload(ByteString.copyFromUtf8("{\"amount\":100}"))
                        .setSourceRowJson("{\"amount\":999}")
                        .addFieldDiffs(
                                FieldDiff.newBuilder()
                                        .setFieldName("amount")
                                        .setCarveValue("100")
                                        .setSourceValue("999")
                                        .setIsPiiField(false)
                                        .build())
                        .setEventHash(ByteString.copyFrom(new byte[32]))
                        .setMerklePath(ByteString.copyFromUtf8("siblings"))
                        .setLeafIndex(42)
                        .build();
        Anomaly decoded = Anomaly.parseFrom(a.toByteArray());
        assertEquals(a, decoded);
        assertEquals("tx-456", decoded.getTxId());
        assertEquals(1, decoded.getFieldDiffsCount());
        assertEquals("amount", decoded.getFieldDiffs(0).getFieldName());
    }

    @Test
    void article_12_coverage_roundtrip() throws InvalidProtocolBufferException {
        Article12Coverage cov =
                Article12Coverage.newBuilder()
                        .setArticle121(Article12Coverage.ComplianceStatus.VERIFIED)
                        .setArticle122A(Article12Coverage.ComplianceStatus.VERIFIED)
                        .setArticle122B(Article12Coverage.ComplianceStatus.NOT_OBSERVED)
                        .setArticle122C(Article12Coverage.ComplianceStatus.NOT_APPLICABLE)
                        .setArticle122D(Article12Coverage.ComplianceStatus.VERIFIED)
                        .setArticle123(Article12Coverage.ComplianceStatus.VERIFIED)
                        .setArticle124(Article12Coverage.ComplianceStatus.NOT_OBSERVED)
                        .build();
        Article12Coverage decoded = Article12Coverage.parseFrom(cov.toByteArray());
        assertEquals(cov, decoded);
    }

    @Test
    void methodology_roundtrip() throws InvalidProtocolBufferException {
        Methodology m =
                Methodology.newBuilder()
                        .addComparedColumns("amount")
                        .addComparedColumns("merchant_id")
                        .addPiiColumns("customer_id")
                        .setPiiKeyId("default")
                        .setTimeToleranceMs(5000L)
                        .build();
        Methodology decoded = Methodology.parseFrom(m.toByteArray());
        assertEquals(m, decoded);
        assertEquals(2, decoded.getComparedColumnsCount());
    }

    @Test
    void tsa_anchor_roundtrip() throws InvalidProtocolBufferException {
        TsaAnchor t =
                TsaAnchor.newBuilder()
                        .setAnchorTimeHlc(1715817600000L)
                        .setChainHeadAtAnchor(ByteString.copyFrom(new byte[32]))
                        .setTsaTokenDer(ByteString.copyFromUtf8("der-token-bytes"))
                        .setTsaProvider("DigiCert")
                        .build();
        TsaAnchor decoded = TsaAnchor.parseFrom(t.toByteArray());
        assertEquals(t, decoded);
        assertEquals("DigiCert", decoded.getTsaProvider());
    }

    @Test
    void attestation_roundtrip() throws InvalidProtocolBufferException {
        Attestation att =
                Attestation.newBuilder()
                        .setCanonicalHash(ByteString.copyFrom(new byte[32]))
                        .setSignature(ByteString.copyFromUtf8("ecdsa-sig"))
                        .setProducerKeyFingerprint(ByteString.copyFrom(new byte[32]))
                        .setAttestationHlc(1715817600000L)
                        .build();
        Attestation decoded = Attestation.parseFrom(att.toByteArray());
        assertEquals(att, decoded);
    }

    @Test
    void v0_1_2_extended_fields_roundtrip() throws InvalidProtocolBufferException {
        // USER.REPORT.UPGRADE.V2 Phase 1 : new fields 18-26 are additive.
        CanonicalReport original =
                CanonicalReport.newBuilder()
                        .setSchemaVersion("carvetrace.report.v1")
                        .setGeneratedAtHlc(1715817600000L)
                        .setVerdict(CanonicalReport.Verdict.VERIFIED)
                        .setProducerId("acme-payments")
                        .setProducerDisplayName("Acme Payments — EU Shard")
                        .setProducerShardId(7)
                        .setSourceName("postgres-payments-prod")
                        .setPeriodFromUtc("2026-05-15T00:00:00Z")
                        .setPeriodToUtc("2026-05-15T23:59:59Z")
                        .setGeneratedAtUtc("2026-05-16T00:05:00Z")
                        .addEventManifest(
                                EventManifestEntry.newBuilder()
                                        .setEventHash(ByteString.copyFrom(new byte[32]))
                                        .setPayloadDigest(ByteString.copyFrom(new byte[32]))
                                        .setEventType("ai.inference")
                                        .setSchemaHash(ByteString.copyFrom(new byte[32]))
                                        .setHlc(1715731201000L)
                                        .setHlcUtc("2026-05-15T00:00:01Z")
                                        .setChainSeq(0)
                                        .addSignerFingerprints(ByteString.copyFrom(new byte[32]))
                                        .build())
                        .addOversightReferences(
                                HumanOversightReference.newBuilder()
                                        .setOversightEventHash(ByteString.copyFrom(new byte[32]))
                                        .setReferencedEventHash(ByteString.copyFrom(new byte[32]))
                                        .setReviewerFingerprint("a".repeat(64))
                                        .setAction("APPROVE")
                                        .setRationale("model output matches policy")
                                        .setOversightHlc(1715731300000L)
                                        .build())
                        .build();
        byte[] bytes = original.toByteArray();
        CanonicalReport decoded = CanonicalReport.parseFrom(bytes);
        assertEquals(original, decoded);
        assertEquals("acme-payments", decoded.getProducerId());
        assertEquals(7, decoded.getProducerShardId());
        assertEquals(1, decoded.getEventManifestCount());
        assertEquals("ai.inference", decoded.getEventManifest(0).getEventType());
        assertEquals(1, decoded.getOversightReferencesCount());
        assertEquals("APPROVE", decoded.getOversightReferences(0).getAction());
    }

    @Test
    void v0_1_2_extended_fields_deterministic_byte_identity()
            throws InvalidProtocolBufferException {
        // The new fields MUST also satisfy deterministic byte-identity, since
        // canonical_hash is computed via deterministic serialization and any
        // ambiguity would break signature verification across implementations.
        CanonicalReport a =
                CanonicalReport.newBuilder()
                        .setSchemaVersion("carvetrace.report.v1")
                        .setProducerId("p1")
                        .setProducerShardId(3)
                        .setPeriodFromUtc("2026-05-15T00:00:00Z")
                        .addEventManifest(
                                EventManifestEntry.newBuilder()
                                        .setEventType("ai.inference")
                                        .setChainSeq(0)
                                        .build())
                        .addEventManifest(
                                EventManifestEntry.newBuilder()
                                        .setEventType("human.oversight")
                                        .setChainSeq(1)
                                        .build())
                        .build();
        CanonicalReport b =
                CanonicalReport.newBuilder()
                        .addEventManifest(
                                EventManifestEntry.newBuilder()
                                        .setChainSeq(0)
                                        .setEventType("ai.inference")
                                        .build())
                        .addEventManifest(
                                EventManifestEntry.newBuilder()
                                        .setChainSeq(1)
                                        .setEventType("human.oversight")
                                        .build())
                        .setPeriodFromUtc("2026-05-15T00:00:00Z")
                        .setProducerShardId(3)
                        .setProducerId("p1")
                        .setSchemaVersion("carvetrace.report.v1")
                        .build();
        assertArrayEquals(
                a.toByteArray(),
                b.toByteArray(),
                "Extended v0.1.2 fields must also be byte-identical under"
                        + " deterministic serialization");
    }

    @Test
    void v0_1_2_backcompat_v0_1_1_decode_succeeds() throws InvalidProtocolBufferException {
        // A v0.1.1-style report (no new fields) MUST still decode under the
        // v0.1.2 schema with default values for the additive fields.
        CanonicalReport legacy =
                CanonicalReport.newBuilder()
                        .setSchemaVersion("carvetrace.report.v1")
                        .setGeneratedAtHlc(1715817600000L)
                        .setVerdict(CanonicalReport.Verdict.VERIFIED)
                        .setEventsCount(42L)
                        .build();
        byte[] legacyBytes = legacy.toByteArray();
        CanonicalReport decoded = CanonicalReport.parseFrom(legacyBytes);
        assertEquals(legacy, decoded);
        assertEquals("", decoded.getProducerId());
        assertEquals(0, decoded.getProducerShardId());
        assertEquals(0, decoded.getEventManifestCount());
        assertEquals(0, decoded.getOversightReferencesCount());
    }

    @Test
    void event_manifest_entry_multi_party_signers_roundtrip()
            throws InvalidProtocolBufferException {
        EventManifestEntry e =
                EventManifestEntry.newBuilder()
                        .setEventHash(ByteString.copyFrom(new byte[32]))
                        .setEventType("compound.multiparty")
                        .setChainSeq(17)
                        .addSignerFingerprints(ByteString.copyFromUtf8("signer-a"))
                        .addSignerFingerprints(ByteString.copyFromUtf8("signer-b"))
                        .addSignerFingerprints(ByteString.copyFromUtf8("signer-c"))
                        .build();
        EventManifestEntry decoded = EventManifestEntry.parseFrom(e.toByteArray());
        assertEquals(e, decoded);
        assertEquals(3, decoded.getSignerFingerprintsCount());
    }

    @Test
    void serialization_is_deterministic_via_explicit_tag_order()
            throws InvalidProtocolBufferException {
        // Two CanonicalReports built field-by-field in different builder-method orders
        // MUST produce byte-identical encodings, because the proto3 wire format orders by
        // tag number. This is the property the verifier relies on to recompute canonical_hash.
        CanonicalReport a =
                CanonicalReport.newBuilder()
                        .setSchemaVersion("carvetrace.report.v1")
                        .setGeneratedAtHlc(123L)
                        .setVerdict(CanonicalReport.Verdict.VERIFIED)
                        .setEventsCount(5L)
                        .setMatchedCount(5L)
                        .build();
        CanonicalReport b =
                CanonicalReport.newBuilder()
                        .setMatchedCount(5L)
                        .setEventsCount(5L)
                        .setVerdict(CanonicalReport.Verdict.VERIFIED)
                        .setGeneratedAtHlc(123L)
                        .setSchemaVersion("carvetrace.report.v1")
                        .build();
        assertArrayEquals(
                a.toByteArray(),
                b.toByteArray(),
                "proto3 deterministic encoding MUST yield byte-identical bytes regardless of"
                        + " builder-call order — this property underpins canonical_hash recomputation");
    }
}
