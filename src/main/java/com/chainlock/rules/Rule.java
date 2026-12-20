package com.chainlock.rules;
import com.chainlock.model.*;
import java.util.List;
public interface Rule {
    List<Finding> evaluate(List<LogEvent> events, List<Evidence> evidence);
}

