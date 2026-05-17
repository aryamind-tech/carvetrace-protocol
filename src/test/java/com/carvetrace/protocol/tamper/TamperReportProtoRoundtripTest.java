/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.tamper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.carvetrace.protocol.report.proto.Attestation;
import com.carvetrace.protocol.report.proto.TsaAnchor;
import com.carvetrace.protocol.tamper.proto.TamperReport;
import com.carvetrace.protocol.tamper.proto.TamperType;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

class TamperReportProtoRoundtripTest {

    @Test
    void minimal_tamper_report_roundtrip() throws InvalidProtocolBufferException {
        TamperReport r =
                TamperReport.newBuilder()
                        .setSchemaVersion("carvetrace.tamper-report.v1")
                        .setGeneratedAtHlc(1715817600000L)
                        .setGeneratedAtUtc("2026-05-16T00:00:00Z")
                        .setProducerId("acme-payments")
                        .setProducerDisplayName("Acme Payments")
                        .setProducerShardId(7)
                        .setProducerKeyFingerprint(ByteString.copyFrom(new byte[32]))
                        .setCarveDataSource("/var/lib/carvetrace/payments")
                        .setType(TamperType.TAMPER_CHAIN_LINK_BROKEN)
                        .setFirstDivergenceSeq(42)
                        .setFirstDivergenceEventHash(ByteString.copyFrom(new byte[32]))
                        .setExpectedParentHash(ByteString.copyFrom(new byte[32]))
                        .setActualParentHash(ByteString.copyFrom(new byte[32]))
                        .setDivergenceReason("event 42 parent_hash != event 41 hash")
                        .setAxisAttribution("chain_integrity")
                        .setDetectionWindowUtc(
                                "between 2026-05-15T12:00:00Z and 2026-05-15T18:00:00Z")
                        .setEventsChecked(100)
                        .setCheckDurationMs(1500)
                        .build();
        TamperReport decoded = TamperReport.parseFrom(r.toByteArray());
        assertEquals(r, decoded);
        assertEquals(TamperType.TAMPER_CHAIN_LINK_BROKEN, decoded.getType());
        assertEquals(42L, decoded.getFirstDivergenceSeq());
        assertEquals("chain_integrity", decoded.getAxisAttribution());
    }

    @Test
    void tamper_report_with_anchors_and_attestation_roundtrip()
            throws InvalidProtocolBufferException {
        TsaAnchor pre =
                TsaAnchor.newBuilder()
                        .setAnchorTimeHlc(1715731200000L)
                        .setChainHeadAtAnchor(ByteString.copyFrom(new byte[32]))
                        .setTsaTokenDer(ByteString.copyFromUtf8("pre-der"))
                        .setTsaProvider("DigiCert")
                        .build();
        TsaAnchor post =
                TsaAnchor.newBuilder()
                        .setAnchorTimeHlc(1715817600000L)
                        .setChainHeadAtAnchor(ByteString.copyFrom(new byte[32]))
                        .setTsaTokenDer(ByteString.copyFromUtf8("post-der"))
                        .setTsaProvider("Sectigo")
                        .build();
        Attestation att =
                Attestation.newBuilder()
                        .setCanonicalHash(ByteString.copyFrom(new byte[32]))
                        .setSignature(ByteString.copyFromUtf8("sig-bytes"))
                        .setProducerKeyFingerprint(ByteString.copyFrom(new byte[32]))
                        .setAttestationHlc(1715817600000L)
                        .build();
        TamperReport r =
                TamperReport.newBuilder()
                        .setSchemaVersion("carvetrace.tamper-report.v1")
                        .setType(TamperType.TAMPER_SIGNATURE_INVALID)
                        .setPreDivergenceAnchor(pre)
                        .setPostDivergenceAnchor(post)
                        .setAttestation(att)
                        .build();
        TamperReport decoded = TamperReport.parseFrom(r.toByteArray());
        assertEquals(r, decoded);
        assertEquals("DigiCert", decoded.getPreDivergenceAnchor().getTsaProvider());
        assertEquals("Sectigo", decoded.getPostDivergenceAnchor().getTsaProvider());
        assertEquals(ByteString.copyFromUtf8("sig-bytes"), decoded.getAttestation().getSignature());
    }

    @Test
    void serialization_is_deterministic() throws InvalidProtocolBufferException {
        // Same property the report-side relies on : two builds with identical inputs in different
        // call orders must produce byte-identical encodings.
        TamperReport a =
                TamperReport.newBuilder()
                        .setSchemaVersion("carvetrace.tamper-report.v1")
                        .setProducerId("p1")
                        .setFirstDivergenceSeq(5)
                        .setType(TamperType.TAMPER_CHAIN_LINK_BROKEN)
                        .build();
        TamperReport b =
                TamperReport.newBuilder()
                        .setType(TamperType.TAMPER_CHAIN_LINK_BROKEN)
                        .setFirstDivergenceSeq(5)
                        .setProducerId("p1")
                        .setSchemaVersion("carvetrace.tamper-report.v1")
                        .build();
        assertArrayEquals(a.toByteArray(), b.toByteArray());
    }

    @Test
    void all_tamper_types_roundtrip() throws InvalidProtocolBufferException {
        for (TamperType t : TamperType.values()) {
            if (t == TamperType.UNRECOGNIZED) continue;
            TamperReport r = TamperReport.newBuilder().setType(t).build();
            assertEquals(t, TamperReport.parseFrom(r.toByteArray()).getType());
        }
    }
}
