package com.chainlock.service;
import com.chainlock.model.*;
import java.util.*;
public final class TimelineService {
    public List<LogEvent> order(List<LogEvent> events) {
        return events.stream().sorted(Comparator.comparing(LogEvent::timestamp).thenComparingLong(LogEvent::id)).toList();
    }
}

