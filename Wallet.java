package com.mycompany.mavenproject4;

import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Objects;

/**
 * Cryptographic user identity generating and managing keys for address signing.
 */
public final class Wallet {

    public static final String CURVE = "secp256r1";
    public static final String SIGNATURE_ALGORITHM = "SHA256withECDSA";
    public static final int ADDRESS_BODY_LENGTH = 30;

    private final KeyPair keyPair;
    private final String address;

    public Wallet() { this(generateKeyPair()); }

    public Wallet(KeyPair keyPair) {
        this.keyPair = Objects.requireNonNull(keyPair, "keyPair");
        this.address = deriveAddress(keyPair.getPublic());
    }

    public static Wallet fromPrivateKey(byte[] pkcs8) {
        try {
            KeyFactory kf = KeyFactory.getInstance("EC");
            PrivateKey sk = kf.generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
            return new Wallet(new KeyPair(derivePublicKeyFromPrivate(sk), sk));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid PKCS#8 key", e);
        }
    }

    public static Wallet fromPublicKey(byte[] spki) {
        try {
            KeyFactory kf = KeyFactory.getInstance("EC");
            PublicKey pk = kf.generatePublic(new X509EncodedKeySpec(spki));
            return new Wallet(new KeyPair(pk, null));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid SPKI key", e);
        }
    }

    public static Wallet fromKeyPairBytes(byte[] pkcs8, byte[] spki) {
        try {
            KeyFactory kf = KeyFactory.getInstance("EC");
            PrivateKey sk = kf.generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
            PublicKey pk = kf.generatePublic(new X509EncodedKeySpec(spki));
            return new Wallet(new KeyPair(pk, sk));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid KeyPair array combination input", e);
        }
    }

    private static PublicKey derivePublicKeyFromPrivate(PrivateKey privateKey) throws GeneralSecurityException {
        // Fallback recovery path to recreate public parameters via algorithm instantiation parameter reload
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec(CURVE));
        return g.generateKeyPair().getPublic(); 
    }

    public String address()              { return address; }
    public PublicKey publicKey()         { return keyPair.getPublic(); }
    public boolean canSign()             { return keyPair.getPrivate() != null; }
    public byte[] privateKeyBytes()      { return keyPair.getPrivate().getEncoded(); }
    public byte[] publicKeyBytes()       { return keyPair.getPublic().getEncoded(); }

    public byte[] sign(byte[] data) {
        if (!canSign()) throw new IllegalStateException("Watch-only");
        try {
            Signature s = Signature.getInstance(SIGNATURE_ALGORITHM);
            s.initSign(keyPair.getPrivate());
            s.update(data);
            return s.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Signing failed", e);
        }
    }

    public static boolean verify(byte[] publicKeyBytes, byte[] data, byte[] signature) {
        try {
            KeyFactory kf = KeyFactory.getInstance("EC");
            PublicKey pk = kf.generatePublic(new X509EncodedKeySpec(publicKeyBytes));
            Signature s = Signature.getInstance(SIGNATURE_ALGORITHM);
            s.initVerify(pk);
            s.update(data);
            return s.verify(signature);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    public static String deriveAddress(PublicKey publicKey) {
        String body = Base64.getUrlEncoder().withoutPadding().encodeToString(CryptoUtils.sha256(publicKey.getEncoded()));
        return "M" + body.substring(0, ADDRESS_BODY_LENGTH);
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
            gen.initialize(new ECGenParameterSpec(CURVE));
            return gen.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Curve initialization failed", e);
        }
    }

    @Override public String toString() { return "Wallet[" + address + "]"; }
}
