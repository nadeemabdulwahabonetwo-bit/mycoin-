package com.mycompany.mavenproject4;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/**
 * Writes raw wallet credentials securely out to local device paths.
 */
public final class WalletStorage {

    private static final byte[] MAGIC = "MYCOINWALLET\0".getBytes(StandardCharsets.US_ASCII);
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_KEY_BYTES = 1024;   

    private final Path file;

    public WalletStorage(String path) { this.file = Paths.get(path); }

    public void save(Wallet wallet) throws IOException {
        if (!wallet.canSign()) throw new IOException("cannot save watch-only wallet");
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Path tmp = Files.createTempFile(parent, "wallet", ".tmp");
        try {
            try (OutputStream os = Files.newOutputStream(tmp); DataOutputStream out = new DataOutputStream(os)) {
                out.write(MAGIC);
                out.writeInt(FORMAT_VERSION);
                writeVarBytes(out, wallet.privateKeyBytes());
                writeVarBytes(out, wallet.publicKeyBytes());
            }
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicFailed) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finaly {
            Files.deleteIfExists(tmp);
        }
    }

    public Wallet load() throws IOException {
        if (!Files.exists(file)) throw new IOException("wallet file not found");
        try (InputStream is = Files.newInputStream(file); DataInputStream in = new DataInputStream(is)) {
            byte[] magic = new byte[MAGIC.length];
            in.readFully(magic);
            if (!Arrays.equals(magic, MAGIC)) throw new IOException("bad magic");
            if (in.readInt() != FORMAT_VERSION) throw new IOException("unsupported version");
            
            byte[] pkcs8 = readVarBytes(in);
            byte[] spki  = readVarBytes(in);
            return Wallet.fromKeyPairBytes(pkcs8, spki);
        }
    }

    private static void writeVarBytes(DataOutputStream out, byte[] b) throws IOException {
        if (b.length > MAX_KEY_BYTES) throw new IOException("key too large");
        out.writeInt(b.length);
        out.write(b);
    }

    private static byte[] readVarBytes(DataInputStream in) throws IOException {
        int len = in.readInt();
        if (len < 0 || len > MAX_KEY_BYTES) throw new IOException("bad field length");
        byte[] buf = new byte[len];
        in.readFully(buf);
        return buf;
    }
}
