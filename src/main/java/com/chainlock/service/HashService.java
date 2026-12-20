package com.chainlock.service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import java.util.function.LongConsumer;

public final class HashService {
    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    public String sha256(byte[] bytes) {
        return HexFormat.of().formatHex(digest().digest(bytes));
    }
    public String sha256(String text) { return sha256(text.getBytes(StandardCharsets.UTF_8)); }
    public String sha256(Path path) throws IOException { return sha256(path, n -> {}); }
    public String sha256(Path path, LongConsumer progress) throws IOException {
        MessageDigest digest = digest();
        byte[] buffer = new byte[64 * 1024];
        long count = 0;
        try (InputStream in = Files.newInputStream(path)) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Hashing cancelled.");
                digest.update(buffer, 0, n);
                count += n;
                progress.accept(count);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}

