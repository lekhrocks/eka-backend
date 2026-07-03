package com.eka.test.support;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

public final class TestJwtKeyInitializer {

    private static final String PRIVATE_KEY;
    private static final String PUBLIC_KEY;

    static {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair pair = gen.generateKeyPair();
            PRIVATE_KEY = "-----BEGIN PRIVATE KEY-----\n" +
                    Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPrivate().getEncoded()) +
                    "\n-----END PRIVATE KEY-----";
            PUBLIC_KEY = "-----BEGIN PUBLIC KEY-----\n" +
                    Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPublic().getEncoded()) +
                    "\n-----END PUBLIC KEY-----";
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static String getPrivateKeyPem() { return PRIVATE_KEY; }
    public static String getPublicKeyPem() { return PUBLIC_KEY; }

    private TestJwtKeyInitializer() {}
}
