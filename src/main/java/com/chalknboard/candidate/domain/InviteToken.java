package com.chalknboard.candidate.domain;

import com.chalknboard.shared.domain.BusinessRuleException;

/** Opaque invite token value carried by the exam access link. Never blank once assigned. */
public record InviteToken(String value) {

    public InviteToken {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException("INVALID_INVITE_TOKEN");
        }
    }

    public static InviteToken of(String raw) {
        return new InviteToken(raw);
    }
}
