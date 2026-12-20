package com.chainlock.model;
import java.time.Instant;
public record Evidence(long id, long caseId, String fileName, String path, long size, String sha256,
                       Instant created, Instant modified, Instant addedAt, String metadata,
                       String verificationStatus) {}

