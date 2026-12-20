package com.chainlock.service;

import com.chainlock.model.Evidence;
import java.io.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;

public final class IntegrityLabService {
    public record Result(String storedHash, String changedHash, boolean originalUnchanged) {}
    private final HashService hashes;
    public IntegrityLabService(HashService hashes) { this.hashes=hashes; }
    public Result run(Evidence item) throws IOException {
        Path original=Path.of(item.path());
        String before=hashes.sha256(original);
        if(!before.equals(item.sha256()))
            throw new IOException("The original file no longer matches its stored fingerprint. Verify it before running the lab.");
        Path temp=Files.createTempFile("chainlock-integrity-", ".tmp");
        try {
            Files.copy(original,temp,StandardCopyOption.REPLACE_EXISTING);
            try (FileChannel channel=FileChannel.open(temp,StandardOpenOption.READ,StandardOpenOption.WRITE)) {
                ByteBuffer b=ByteBuffer.allocate(1);
                if (channel.read(b)!=1) throw new IOException("An empty file has no byte to change.");
                b.flip(); byte changed=(byte)(b.get() ^ 1);
                channel.position(0); channel.write(ByteBuffer.wrap(new byte[]{changed}));
            }
            String changedHash=hashes.sha256(temp);
            return new Result(item.sha256(),changedHash,before.equals(hashes.sha256(original)));
        } finally { Files.deleteIfExists(temp); }
    }
}

