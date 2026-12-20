package com.chainlock.rules;
import com.chainlock.model.*;
import java.time.*;
import java.util.*;

public final class OffHoursRule implements Rule {
    public static final LocalTime START = LocalTime.of(8, 0), END = LocalTime.of(18, 0);
    public List<Finding> evaluate(List<LogEvent> events, List<Evidence> evidence) {
        List<Finding> result = new ArrayList<>();
        for (var e : events) {
            LocalTime t = e.timestamp().atOffset(ZoneOffset.UTC).toLocalTime();
            if (e.eventId() != 4624 || e.isMachineAccount() || e.username().isBlank()
                    || (!t.isBefore(START) && t.isBefore(END))) continue;
            int h = t.getHour();
            String note = (h % 12 == 0 ? 12 : h % 12) + (h < 12 ? " a.m.!" : " p.m.!");
            result.add(new Finding(0, e.caseId(), "OffHoursRule", Severity.MEDIUM, "Off-hours login",
                e.username() + " logged in outside the 08:00–18:00 UTC window.", note, List.of(e.id()), e.timestamp()));
        }
        return result;
    }
}

