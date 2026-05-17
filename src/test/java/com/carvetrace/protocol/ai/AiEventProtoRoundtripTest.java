/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.carvetrace.protocol.ai.proto.AiInferenceEvent;
import com.carvetrace.protocol.ai.proto.AiSessionEnded;
import com.carvetrace.protocol.ai.proto.AiSessionEvent;
import com.carvetrace.protocol.ai.proto.AiSessionStarted;
import com.carvetrace.protocol.ai.proto.EndReason;
import com.carvetrace.protocol.ai.proto.HumanOversightEvent;
import com.carvetrace.protocol.ai.proto.OperatorHandover;
import com.carvetrace.protocol.ai.proto.OperatorIdentity;
import com.carvetrace.protocol.ai.proto.OperatorType;
import com.carvetrace.protocol.ai.proto.OversightAction;
import com.carvetrace.protocol.ai.proto.RetentionEvent;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

class AiEventProtoRoundtripTest {

    @Test
    void ai_inference_roundtrip() throws InvalidProtocolBufferException {
        AiInferenceEvent original =
                AiInferenceEvent.newBuilder()
                        .setModelId("test-model-v1.0")
                        .setModelVersionHash(ByteString.copyFrom(new byte[32]))
                        .setInputDataReference("s3://test/abc")
                        .setDecision("APPROVED")
                        .setConfidence(0.94)
                        .setInferenceHlc(1234567890123L)
                        .build();
        byte[] bytes = original.toByteArray();
        AiInferenceEvent decoded = AiInferenceEvent.parseFrom(bytes);
        assertEquals(original, decoded);
        assertEquals("test-model-v1.0", decoded.getModelId());
        assertEquals(0.94, decoded.getConfidence());
    }

    @Test
    void human_oversight_roundtrip() throws InvalidProtocolBufferException {
        HumanOversightEvent original =
                HumanOversightEvent.newBuilder()
                        .setInferenceEventHash(ByteString.copyFrom(new byte[32]))
                        .setReviewerId("reviewer-abc")
                        .setAction(OversightAction.APPROVE)
                        .setRationale("Confirmed.")
                        .setReviewedHlc(1234L)
                        .setReviewerKeyFingerprint(ByteString.copyFrom(new byte[32]))
                        .build();
        AiInferenceEvent.parseFrom(new byte[0]); // exercise parser
        byte[] bytes = original.toByteArray();
        HumanOversightEvent decoded = HumanOversightEvent.parseFrom(bytes);
        assertEquals(original, decoded);
        assertEquals(OversightAction.APPROVE, decoded.getAction());
    }

    @Test
    void ai_session_started_ended_oneof() throws InvalidProtocolBufferException {
        AiSessionEvent started =
                AiSessionEvent.newBuilder()
                        .setStarted(
                                AiSessionStarted.newBuilder()
                                        .setSessionId("batch-2026-05-14")
                                        .setModelId("model-v1")
                                        .setStartedHlc(1000L)
                                        .build())
                        .build();
        AiSessionEvent ended =
                AiSessionEvent.newBuilder()
                        .setEnded(
                                AiSessionEnded.newBuilder()
                                        .setSessionId("batch-2026-05-14")
                                        .setReason(EndReason.NORMAL)
                                        .setEndedHlc(2000L)
                                        .build())
                        .build();
        AiSessionEvent rs = AiSessionEvent.parseFrom(started.toByteArray());
        AiSessionEvent re = AiSessionEvent.parseFrom(ended.toByteArray());
        assertEquals(AiSessionEvent.EventCase.STARTED, rs.getEventCase());
        assertEquals(AiSessionEvent.EventCase.ENDED, re.getEventCase());
        assertEquals("batch-2026-05-14", rs.getStarted().getSessionId());
        assertEquals(EndReason.NORMAL, re.getEnded().getReason());
    }

    @Test
    void retention_event_roundtrip() throws InvalidProtocolBufferException {
        RetentionEvent r =
                RetentionEvent.newBuilder()
                        .setPolicyYaml("kind: older_than\nage_days: 540")
                        .setPreRetentionChainRoot(ByteString.copyFrom(new byte[32]))
                        .setPostRetentionChainRoot(ByteString.copyFrom(new byte[32]))
                        .setArchiveProofHash(ByteString.copyFrom(new byte[32]))
                        .setArchiveUri("s3://archive/year=2024/")
                        .setArchivedEventCount(1_000_000L)
                        .setDeleteFromPrimary(false)
                        .setAppliedHlc(99999L)
                        .build();
        RetentionEvent decoded = RetentionEvent.parseFrom(r.toByteArray());
        assertEquals(r, decoded);
        assertEquals(1_000_000L, decoded.getArchivedEventCount());
        assertFalse(decoded.getDeleteFromPrimary());
    }

    @Test
    void ai_session_started_with_operator_roundtrip() throws InvalidProtocolBufferException {
        OperatorIdentity op =
                OperatorIdentity.newBuilder()
                        .setType(OperatorType.OPERATOR_TYPE_HUMAN_INDIVIDUAL)
                        .setOperatorPseudonym("sha256-of-subject")
                        .setOperatorOrgId("acme-corp-prod")
                        .setOperatorDepartment("compliance")
                        .setOperatorRole("DPO")
                        .setAuthMethod("corporate_sso")
                        .setAuthSessionId("sso-session-123")
                        .setOperatorKeyFingerprint(ByteString.copyFrom(new byte[32]))
                        .build();
        AiSessionEvent started =
                AiSessionEvent.newBuilder()
                        .setStarted(
                                AiSessionStarted.newBuilder()
                                        .setSessionId("batch-2026-05-17")
                                        .setModelId("model-v1")
                                        .setStartedHlc(1000L)
                                        .setOperator(op)
                                        .build())
                        .build();
        AiSessionEvent decoded = AiSessionEvent.parseFrom(started.toByteArray());
        assertEquals(started, decoded);
        assertEquals(
                OperatorType.OPERATOR_TYPE_HUMAN_INDIVIDUAL,
                decoded.getStarted().getOperator().getType());
        assertEquals("DPO", decoded.getStarted().getOperator().getOperatorRole());
    }

    @Test
    void ai_session_ended_with_handover_roundtrip() throws InvalidProtocolBufferException {
        OperatorIdentity from =
                OperatorIdentity.newBuilder()
                        .setType(OperatorType.OPERATOR_TYPE_HUMAN_INDIVIDUAL)
                        .setOperatorPseudonym("hash-A")
                        .setOperatorRole("Day Operator")
                        .build();
        OperatorIdentity to =
                OperatorIdentity.newBuilder()
                        .setType(OperatorType.OPERATOR_TYPE_HUMAN_INDIVIDUAL)
                        .setOperatorPseudonym("hash-B")
                        .setOperatorRole("Night Operator")
                        .build();
        AiSessionEvent ended =
                AiSessionEvent.newBuilder()
                        .setEnded(
                                AiSessionEnded.newBuilder()
                                        .setSessionId("batch-2026-05-17")
                                        .setReason(EndReason.NORMAL)
                                        .setEndedHlc(2000L)
                                        .setFinalOperator(to)
                                        .addHandovers(
                                                OperatorHandover.newBuilder()
                                                        .setHandoverHlc(1500L)
                                                        .setFromOperator(from)
                                                        .setToOperator(to)
                                                        .setReason("shift_change")
                                                        .build())
                                        .build())
                        .build();
        AiSessionEvent decoded = AiSessionEvent.parseFrom(ended.toByteArray());
        assertEquals(ended, decoded);
        assertEquals(1, decoded.getEnded().getHandoversCount());
        assertEquals("shift_change", decoded.getEnded().getHandovers(0).getReason());
        assertEquals("Night Operator", decoded.getEnded().getFinalOperator().getOperatorRole());
    }

    @Test
    void operator_type_enum_ordinals_are_stable() {
        // .ctp persisted — enum values MUST NOT renumber
        assertEquals(0, OperatorType.OPERATOR_TYPE_UNSPECIFIED.getNumber());
        assertEquals(1, OperatorType.OPERATOR_TYPE_HUMAN_INDIVIDUAL.getNumber());
        assertEquals(2, OperatorType.OPERATOR_TYPE_DEPARTMENT.getNumber());
        assertEquals(3, OperatorType.OPERATOR_TYPE_AUTOMATED_SYSTEM.getNumber());
        assertEquals(4, OperatorType.OPERATOR_TYPE_EXTERNAL_AUDITOR.getNumber());
    }

    @Test
    void enum_values_have_stable_ordinals() {
        // .ctp/.ctp persisted — enum values MUST NOT renumber
        assertEquals(0, OversightAction.OVERSIGHT_ACTION_UNSPECIFIED.getNumber());
        assertEquals(1, OversightAction.APPROVE.getNumber());
        assertEquals(2, OversightAction.OVERRIDE.getNumber());
        assertEquals(3, OversightAction.ESCALATE.getNumber());
        assertEquals(4, OversightAction.DEFER.getNumber());
        assertEquals(0, EndReason.END_REASON_UNSPECIFIED.getNumber());
        assertEquals(1, EndReason.NORMAL.getNumber());
        assertEquals(2, EndReason.TIMEOUT.getNumber());
        assertEquals(3, EndReason.OPERATOR_ABORT.getNumber());
        assertEquals(4, EndReason.ERROR.getNumber());
    }
}
