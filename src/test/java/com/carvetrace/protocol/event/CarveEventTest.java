/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.carvetrace.protocol.chain.HashComputer;
import java.util.List;
import org.junit.jupiter.api.Test;

class CarveEventTest {

    private byte[] sha(byte b, int len) {
        byte[] x = new byte[len];
        x[0] = b;
        return x;
    }

    @Test
    void single_party_constructor_legacy() {
        CarveEvent e =
                new CarveEvent(
                        new EventHash(new byte[32]),
                        EventHash.GENESIS,
                        100L,
                        sha((byte) 1, 32),
                        sha((byte) 2, HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH),
                        "payload".getBytes(),
                        new byte[] {0x30, 0x44},
                        List.of());
        assertEquals(MultiPartyMode.NONE, e.multiPartyMode());
        assertTrue(e.additionalSigners().isEmpty());
        assertEquals(1, e.signatures().size());
        assertEquals(0, e.thresholdRequired());
    }

    @Test
    void payload_size_limit_enforced() {
        byte[] tooLarge = new byte[CarveEvent.MAX_PAYLOAD_BYTES + 1];
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new CarveEvent(
                                new EventHash(new byte[32]),
                                EventHash.GENESIS,
                                100L,
                                sha((byte) 1, 32),
                                sha((byte) 2, HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH),
                                tooLarge,
                                new byte[] {0x30},
                                List.of()));
    }

    @Test
    void schema_hash_must_be_32_bytes() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new CarveEvent(
                                new EventHash(new byte[32]),
                                EventHash.GENESIS,
                                100L,
                                new byte[16], // wrong size
                                sha((byte) 2, HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH),
                                "p".getBytes(),
                                new byte[] {0x30},
                                List.of()));
    }

    @Test
    void intended_after_max_size_enforced() {
        EventHash[] hashes = new EventHash[CarveEvent.MAX_INTENDED_AFTER_SIZE + 1];
        for (int i = 0; i < hashes.length; i++) {
            byte[] b = new byte[32];
            b[0] = (byte) i;
            hashes[i] = new EventHash(b);
        }
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new CarveEvent(
                                new EventHash(new byte[32]),
                                EventHash.GENESIS,
                                100L,
                                sha((byte) 1, 32),
                                sha((byte) 2, HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH),
                                "p".getBytes(),
                                new byte[] {0x30},
                                List.of(hashes)));
    }

    @Test
    void equals_compares_byte_content() {
        byte[] schema = sha((byte) 1, 32);
        byte[] fp = sha((byte) 2, HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH);
        byte[] payload = "p".getBytes();
        byte[] sig = new byte[] {0x30};
        CarveEvent a =
                new CarveEvent(
                        new EventHash(new byte[32]),
                        EventHash.GENESIS,
                        100L,
                        schema,
                        fp,
                        payload,
                        sig,
                        List.of());
        CarveEvent b =
                new CarveEvent(
                        new EventHash(new byte[32]),
                        EventHash.GENESIS,
                        100L,
                        schema.clone(),
                        fp.clone(),
                        payload.clone(),
                        sig.clone(),
                        List.of());
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void to_string_contains_key_fields() {
        CarveEvent e =
                new CarveEvent(
                        new EventHash(new byte[32]),
                        EventHash.GENESIS,
                        100L,
                        sha((byte) 1, 32),
                        sha((byte) 2, HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH),
                        "p".getBytes(),
                        new byte[] {0x30},
                        List.of());
        String s = e.toString();
        assertTrue(s.contains("hash="));
        assertTrue(s.contains("hlc=100"));
    }
}
