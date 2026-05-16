/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.protocol.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import org.junit.jupiter.api.Test;

class KeyFingerprintTest {

    private KeyPair p256() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return g.generateKeyPair();
    }

    @Test
    void fingerprint_is_32_bytes() throws Exception {
        byte[] fp = KeyFingerprint.fingerprint(p256().getPublic());
        assertEquals(32, fp.length);
    }

    @Test
    void same_public_key_same_fingerprint() throws Exception {
        KeyPair kp = p256();
        byte[] a = KeyFingerprint.fingerprint(kp.getPublic());
        byte[] b = KeyFingerprint.fingerprint(kp.getPublic());
        assertArrayEquals(a, b);
    }

    @Test
    void different_keys_different_fingerprints() throws Exception {
        byte[] a = KeyFingerprint.fingerprint(p256().getPublic());
        byte[] b = KeyFingerprint.fingerprint(p256().getPublic());
        assertFalse(java.util.Arrays.equals(a, b), "distinct keys → distinct fingerprints");
    }

    @Test
    void to_hex_produces_64_chars() throws Exception {
        byte[] fp = KeyFingerprint.fingerprint(p256().getPublic());
        String full = KeyFingerprint.toFullHex(fp);
        assertEquals(64, full.length());
        // toHex returns abbreviated form
        String abbr = KeyFingerprint.toHex(fp);
        assertNotNull(abbr);
        assertTrue(abbr.length() <= full.length());
    }
}
