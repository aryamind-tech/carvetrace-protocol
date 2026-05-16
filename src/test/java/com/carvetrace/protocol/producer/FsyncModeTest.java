/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.producer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FsyncModeTest {

    @Test
    void enum_values_present() {
        FsyncMode[] values = FsyncMode.values();
        assertTrue(values.length >= 1, "at least one FsyncMode value");
    }

    @Test
    void enum_value_of_round_trip() {
        for (FsyncMode m : FsyncMode.values()) {
            assertEquals(m, FsyncMode.valueOf(m.name()));
        }
    }
}
