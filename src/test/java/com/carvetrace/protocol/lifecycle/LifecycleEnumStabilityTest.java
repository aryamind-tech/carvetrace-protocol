/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.lifecycle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.carvetrace.protocol.lifecycle.proto.RotationTrigger;
import org.junit.jupiter.api.Test;

/**
 * .ctp/.ctp persisted enum stability — RotationTrigger values are baked into existing files. Any
 * renumbering breaks every previously-produced file.
 */
class LifecycleEnumStabilityTest {

    @Test
    void rotation_trigger_ordinals_are_stable() {
        assertEquals(0, RotationTrigger.ROTATION_TRIGGER_UNSPECIFIED.getNumber());
        assertEquals(1, RotationTrigger.TIME_BASED.getNumber());
        assertEquals(2, RotationTrigger.SIZE_BASED.getNumber());
        assertEquals(3, RotationTrigger.MANUAL.getNumber());
        assertEquals(4, RotationTrigger.PRODUCER_STOP.getNumber());
    }
}
