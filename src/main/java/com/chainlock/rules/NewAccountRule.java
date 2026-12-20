package com.chainlock.rules;
import com.chainlock.model.*;
import java.util.*;

public final class NewAccountRule implements Rule {
    public List<Finding> evaluate(List<LogEvent> events, List<Evidence> evidence) {
        return events.stream().filter(e -> e.eventId() == 4720 && !e.isMachineAccount() && !e.username().isBlank())
            .map(e -> new Finding(0, e.caseId(), "NewAccountRule", Severity.MEDIUM, "New account",
                "A new account named " + e.username() + " was created.", e.username(), List.of(e.id()), e.timestamp())).toList();
    }
}

