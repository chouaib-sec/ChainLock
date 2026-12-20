package com.chainlock.model;
import java.time.Instant;
public record Case(long id, String name, String description, String investigator, Instant createdAt) {}

