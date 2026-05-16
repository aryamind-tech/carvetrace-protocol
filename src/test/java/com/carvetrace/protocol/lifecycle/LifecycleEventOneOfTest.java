/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.lifecycle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.carvetrace.protocol.lifecycle.proto.LifecycleEvent;
import com.carvetrace.protocol.lifecycle.proto.ProducerDecommissioned;
import com.carvetrace.protocol.lifecycle.proto.ProducerRegistered;
import com.carvetrace.protocol.lifecycle.proto.ProducerResumed;
import com.carvetrace.protocol.lifecycle.proto.ProducerSuspended;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

class LifecycleEventOneOfTest {

    @Test
    void producer_suspended_roundtrip() throws InvalidProtocolBufferException {
        LifecycleEvent original =
                LifecycleEvent.newBuilder()
                        .setSuspended(
                                ProducerSuspended.newBuilder()
                                        .setProducerId("payments")
                                        .setReason("MAINTENANCE")
                                        .setExpectedResumeAt(1234567890L)
                                        .setLastEventHash(ByteString.copyFrom(new byte[32]))
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(original.toByteArray());
        assertEquals(LifecycleEvent.EventCase.SUSPENDED, decoded.getEventCase());
        assertEquals("payments", decoded.getSuspended().getProducerId());
    }

    @Test
    void producer_resumed_roundtrip() throws InvalidProtocolBufferException {
        LifecycleEvent original =
                LifecycleEvent.newBuilder()
                        .setResumed(
                                ProducerResumed.newBuilder()
                                        .setProducerId("payments")
                                        .setResumedAt(9999L)
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(original.toByteArray());
        assertEquals(LifecycleEvent.EventCase.RESUMED, decoded.getEventCase());
    }

    @Test
    void producer_decommissioned_with_successor() throws InvalidProtocolBufferException {
        LifecycleEvent original =
                LifecycleEvent.newBuilder()
                        .setDecommissioned(
                                ProducerDecommissioned.newBuilder()
                                        .setProducerId("old-payments")
                                        .setSuccessorProducerId("new-payments-v2")
                                        .setLastEventHash(ByteString.copyFrom(new byte[32]))
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(original.toByteArray());
        assertEquals("new-payments-v2", decoded.getDecommissioned().getSuccessorProducerId());
    }

    @Test
    void producer_registered_with_metadata() throws InvalidProtocolBufferException {
        LifecycleEvent original =
                LifecycleEvent.newBuilder()
                        .setProducerRegistered(
                                ProducerRegistered.newBuilder()
                                        .setProducerId("new-producer")
                                        .setProducerKeyFingerprint(
                                                ByteString.copyFrom(new byte[32]))
                                        .setRegisteredHlc(1000L)
                                        .putMetadata("host", "prod-1")
                                        .putMetadata("version", "v1.2.3")
                                        .build())
                        .build();
        LifecycleEvent decoded = LifecycleEvent.parseFrom(original.toByteArray());
        assertEquals(2, decoded.getProducerRegistered().getMetadataCount());
        assertEquals("prod-1", decoded.getProducerRegistered().getMetadataMap().get("host"));
    }
}
