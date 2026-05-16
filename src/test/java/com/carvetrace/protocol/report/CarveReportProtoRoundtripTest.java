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
import com.carvetrace.protocol.report.proto.FieldDiff;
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
