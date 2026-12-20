package com.chainlock.service;
import com.chainlock.rules.Rule;
import com.chainlock.model.*;
import java.util.*;

public final class DetectionEngine {
    private final List<Rule> rules;
    public DetectionEngine() { this(ServiceLoader.load(Rule.class).stream().map(ServiceLoader.Provider::get).toList()); }
    public DetectionEngine(List<Rule> rules) { this.rules = List.copyOf(rules); }
    public List<Finding> analyze(List<LogEvent> events, List<Evidence> evidence) {
        return rules.stream().flatMap(r -> r.evaluate(events, evidence).stream())
            .sorted(Comparator.comparing(Finding::relatedTime).thenComparing(Finding::ruleName)).toList();
    }
}

