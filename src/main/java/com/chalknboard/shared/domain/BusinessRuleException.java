package com.chalknboard.shared.domain;

/** A violated business invariant. The {@code code} is the stable, client-facing error code. */
public class BusinessRuleException extends RuntimeException {

    private final String code;

    public BusinessRuleException(String code) {
        this(code, code);
    }

    public BusinessRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
