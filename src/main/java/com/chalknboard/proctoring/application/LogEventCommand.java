package com.chalknboard.proctoring.application;

import com.chalknboard.proctoring.domain.EventType;
import java.util.Map;

/** A proctoring event reported by the candidate's browser. */
public record LogEventCommand(EventType eventType, Map<String, Object> eventData) {
}
