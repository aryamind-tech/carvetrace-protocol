/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.lifecycle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.carvetrace.protocol.lifecycle.proto.AggregationPartial;
import com.carvetrace.protocol.lifecycle.proto.ExternalTimeAnchor;
import com.carvetrace.protocol.lifecycle.proto.IndexEntry;
import com.carvetrace.protocol.lifecycle.proto.LifecycleEvent;
import com.carvetrace.protocol.lifecycle.proto.NodeTrustEstablished;
import com.carvetrace.protocol.lifecycle.proto.RotationTrigger;
import com.carvetrace.protocol.lifecycle.proto.SegmentRotation;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

class LifecycleEventExtensionsTest {

    @Test
    void segment_rotation_roundtrip() throws InvalidProtocolBufferException {
        LifecycleEvent ev =
                LifecycleEvent.newBuilder()
                        .setSegmentRotation(
                                SegmentRotation.newBuilder()
                                        .setSegmentIndex(0L)
                                        .setSegmentRoot(ByteString.copyFrom(new byte[32]))
                                        .setParentSegmentRoot(ByteString.copyFrom(new byte[32]))
                                        .setRotationHlc(100L)
                                        .setLeafCount(1000L)
                                        .setTrigger(RotationTrigger.SIZE_BASED)
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(ev.toByteArray());
        assertEquals(LifecycleEvent.EventCase.SEGMENT_ROTATION, decoded.getEventCase());
        assertEquals(1000L, decoded.getSegmentRotation().getLeafCount());
        assertEquals(RotationTrigger.SIZE_BASED, decoded.getSegmentRotation().getTrigger());
    }

    @Test
    void node_trust_established_roundtrip() throws InvalidProtocolBufferException {
        LifecycleEvent ev =
                LifecycleEvent.newBuilder()
                        .setNodeTrustEstablished(
                                NodeTrustEstablished.newBuilder()
                                        .setNodeId("backup-1")
                                        .setCertHash(ByteString.copyFrom(new byte[32]))
                                        .setCertDer(
                                                ByteString.copyFrom(
                                                        new byte[] {(byte) 0x30, (byte) 0x82}))
                                        .setEstablishedHlc(5000L)
                                        .setEstablishedVia("TrustOnFirstConnectPolicy")
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(ev.toByteArray());
        assertEquals("backup-1", decoded.getNodeTrustEstablished().getNodeId());
        assertEquals(
                "TrustOnFirstConnectPolicy", decoded.getNodeTrustEstablished().getEstablishedVia());
    }

    @Test
    void external_time_anchor_roundtrip() throws InvalidProtocolBufferException {
        LifecycleEvent ev =
                LifecycleEvent.newBuilder()
                        .setExternalTimeAnchor(
                                ExternalTimeAnchor.newBuilder()
                                        .setAnchoredChainHash(ByteString.copyFrom(new byte[32]))
                                        .setRfc3161Token(
                                                ByteString.copyFrom(
                                                        new byte[] {(byte) 0x30, (byte) 0x82}))
                                        .setTsaIdentity("DigiCert SHA-256 RSA4096 TSA")
                                        .setAnchoredHlc(100000L)
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(ev.toByteArray());
        assertEquals(LifecycleEvent.EventCase.EXTERNAL_TIME_ANCHOR, decoded.getEventCase());
        assertEquals(100000L, decoded.getExternalTimeAnchor().getAnchoredHlc());
    }

    @Test
    void aggregation_partial_with_waiting_for() throws InvalidProtocolBufferException {
        LifecycleEvent ev =
                LifecycleEvent.newBuilder()
                        .setAggregationPartial(
                                AggregationPartial.newBuilder()
                                        .setAggregationId("order-123")
                                        .setReceivedHash(ByteString.copyFrom(new byte[32]))
                                        .addWaitingFor(ByteString.copyFromUtf8("inputA"))
                                        .addWaitingFor(ByteString.copyFromUtf8("inputB"))
                                        .setPartialState(ByteString.copyFromUtf8("state"))
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(ev.toByteArray());
        assertEquals("order-123", decoded.getAggregationPartial().getAggregationId());
        assertEquals(2, decoded.getAggregationPartial().getWaitingForCount());
    }

    @Test
    void index_entry_roundtrip() throws InvalidProtocolBufferException {
        LifecycleEvent ev =
                LifecycleEvent.newBuilder()
                        .setIndexEntry(
                                IndexEntry.newBuilder()
                                        .setPrimaryEventHash(ByteString.copyFrom(new byte[32]))
                                        .setEventType("payment.processed")
                                        .setHlc(1234L)
                                        .setProducerSeq(42L)
                                        .setSchemaHash(ByteString.copyFrom(new byte[32]))
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(ev.toByteArray());
        assertEquals(LifecycleEvent.EventCase.INDEX_ENTRY, decoded.getEventCase());
        assertEquals("payment.processed", decoded.getIndexEntry().getEventType());
        assertEquals(42L, decoded.getIndexEntry().getProducerSeq());
    }
}
