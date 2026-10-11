package com.chalknboard.proctoring.domain;

/** Who caused an activity event. {@code SYSTEM} covers timer-driven and scheduler actions. */
public enum ActorType {
    CANDIDATE,
    ADMIN,
    SYSTEM
}
