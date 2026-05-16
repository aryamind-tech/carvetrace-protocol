/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.carvetrace.protocol.chain.HashComputer;
import java.util.List;
import org.junit.jupiter.api.Test;

class CarveEventMultiPartyTest {

    private byte[] fp(byte b) {
        byte[] x = new byte[HashComputer.PRODUCER_KEY_FINGERPRINT_LENGTH];
        x[0] = b;
        return x;
    }

    private byte[] schema() {
        byte[] x = new byte[32];
        x[0] = 1;
        return x;
    }

    @Test
    void required_all_two_signers() {
        byte[] primSig = new byte[] {0x30, 0x01};
        byte[] secSig = new byte[] {0x30, 0x02};
        CarveEvent e =
                new CarveEvent(
                        new EventHash(new byte[32]),
                        EventHash.GENESIS,
                        100L,
                        schema(),
                        fp((byte) 1),
                        "p".getBytes(),
                        primSig,
                        List.of(),
                        MultiPartyMode.REQUIRED_ALL,
                        List.of(fp((byte) 2)),
                        List.of(primSig, secSig),
                        0);
        assertEquals(MultiPartyMode.REQUIRED_ALL, e.multiPartyMode());
        assertEquals(1, e.additionalSigners().size());
        assertEquals(2, e.signatures().size());
        assertEquals(0, e.thresholdRequired());
    }

    @Test
    void required_all_with_zero_additional_signers_rejected() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new CarveEvent(
                                new EventHash(new byte[32]),
                                EventHash.GENESIS,
                                100L,
                                schema(),
                                fp((byte) 1),
                                "p".getBytes(),
                                new byte[] {0x30},
                                List.of(),
                                MultiPartyMode.REQUIRED_ALL,
                                List.of(), // empty additional signers
                                List.of(new byte[] {0x30}),
                                0));
    }

    @Test
    void threshold_2_of_3_valid() {
        byte[] primSig = new byte[] {0x30, 0x01};
        byte[] sec2 = new byte[] {0x30, 0x02};
        CarveEvent e =
                new CarveEvent(
                        new EventHash(new byte[32]),
                        EventHash.GENESIS,
                        100L,
                        schema(),
                        fp((byte) 1),
                        "p".getBytes(),
                        primSig,
                        List.of(),
                        MultiPartyMode.THRESHOLD,
                        List.of(fp((byte) 2), fp((byte) 3)), // 2 additional → 3 total signers
                        List.of(primSig, sec2), // 2-of-3 signed
                        2);
        assertEquals(MultiPartyMode.THRESHOLD, e.multiPartyMode());
        assertEquals(2, e.thresholdRequired());
        assertEquals(2, e.signatures().size());
    }

    @Test
    void threshold_zero_rejected() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new CarveEvent(
                                new EventHash(new byte[32]),
                                EventHash.GENESIS,
                                100L,
                                schema(),
                                fp((byte) 1),
                                "p".getBytes(),
                                new byte[] {0x30},
                                List.of(),
                                MultiPartyMode.THRESHOLD,
                                List.of(fp((byte) 2)),
                                List.of(new byte[] {0x30}),
                                0)); // threshold=0 rejected
    }

    @Test
    void duplicate_signers_rejected() {
        byte[] primSig = new byte[] {0x30, 0x01};
        byte[] secSig = new byte[] {0x30, 0x02};
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new CarveEvent(
                                new EventHash(new byte[32]),
                                EventHash.GENESIS,
                                100L,
                                schema(),
                                fp((byte) 1),
                                "p".getBytes(),
                                primSig,
                                List.of(),
                                MultiPartyMode.REQUIRED_ALL,
                                List.of(fp((byte) 1)), // same as primary
                                List.of(primSig, secSig),
                                0));
    }
}
