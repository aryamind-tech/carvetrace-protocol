/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.producer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.carvetrace.protocol.event.CarveEvent;
import com.carvetrace.protocol.event.EventHash;
import java.util.List;
import org.junit.jupiter.api.Test;

class WriteResultTest {

    private CarveEvent dummyEvent(byte hashByte) {
        byte[] h = new byte[32];
        h[0] = hashByte;
        return new CarveEvent(
                new EventHash(h),
                EventHash.GENESIS,
                1L,
                new byte[32],
                new byte[32],
                new byte[] {1},
                new byte[] {2},
                List.of());
    }

    @Test
    void written_variant_carries_event_and_was_written_true() {
        CarveEvent e = dummyEvent((byte) 1);
        WriteResult.Written w = new WriteResult.Written(e);
        assertEquals(e.hash(), w.eventHash());
        assertTrue(w.wasWritten());
        assertSame(e, w.event());
    }

    @Test
    void deduplicated_variant_carries_hash_and_was_written_false() {
        byte[] h = new byte[32];
        h[0] = 9;
        EventHash hash = new EventHash(h);
        WriteResult.Deduplicated d = new WriteResult.Deduplicated(hash);
        assertEquals(hash, d.eventHash());
        assertFalse(d.wasWritten());
    }

    @Test
    void write_result_sealed_pattern_matching() {
        CarveEvent e = dummyEvent((byte) 5);
        WriteResult result = new WriteResult.Written(e);
        // sealed-interface pattern matching
        String kind =
                switch (result) {
                    case WriteResult.Written w -> "written";
                    case WriteResult.Deduplicated d -> "deduplicated";
                };
        assertEquals("written", kind);
    }
}
