package com.chainlock.service;

import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.xml.sax.helpers.DefaultHandler;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.*;
import java.util.function.LongConsumer;

public final class FileAnalyzer {
    public record Analysis(Path path, long size, Instant created, Instant modified, String sha256, String metadata) {}
    private final HashService hashes;
    public FileAnalyzer(HashService hashes) { this.hashes = hashes; }
    public Analysis analyze(Path input, LongConsumer progress) throws IOException {
        Path path = input.toAbsolutePath().normalize();
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) throw new IOException("Select a readable regular file.");
        BasicFileAttributes before = Files.readAttributes(path, BasicFileAttributes.class);
        String hash = hashes.sha256(path, progress);
        Metadata metadata = new Metadata();
        metadata.set("resourceName", path.getFileName().toString());
        try (InputStream in = Files.newInputStream(path)) {
            new AutoDetectParser().parse(in, new DefaultHandler(), metadata, new ParseContext());
        } catch (Exception e) {
            throw new IOException("Could not extract file metadata: " + e.getMessage(), e);
        }
        BasicFileAttributes after = Files.readAttributes(path, BasicFileAttributes.class);
        if (before.size() != after.size() || !before.lastModifiedTime().equals(after.lastModifiedTime())
                || !Objects.equals(before.fileKey(), after.fileKey()))
            throw new IOException("File changed during analysis. Please add it again.");
        StringBuilder text = new StringBuilder();
        for (String name : new TreeSet<>(Arrays.asList(metadata.names()))) {
            for (String value : metadata.getValues(name)) text.append(name).append(": ").append(value).append('\n');
        }
        return new Analysis(path, after.size(), after.creationTime().toInstant(),
            after.lastModifiedTime().toInstant(), hash, text.toString());
    }
}

