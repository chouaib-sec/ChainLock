package com.chainlock.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class HashServiceTest {
    @TempDir Path temp;
    private final HashService hashes = new HashService();
    @Test void knownVectorsForBytesAndFiles() throws Exception {
        Path file = temp.resolve("input");
        Files.writeString(file, "");
        String empty = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        assertEquals(empty, hashes.sha256(new byte[0]));
        assertEquals(empty, hashes.sha256(file));
        Files.writeString(file, "abc");
        String abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        assertEquals(abc, hashes.sha256("abc"));
        assertEquals(abc, hashes.sha256(file));
    }
    @Test void streamsAndReportsProgress() throws Exception {
        Path file = temp.resolve("large");
        Files.write(file, new byte[200_000]);
        AtomicLong count = new AtomicLong();
        assertEquals(hashes.sha256(file), hashes.sha256(file, count::set));
        assertEquals(200_000, count.get());
    }
}

