package com.chalknboard.auth.domain;

import com.chalknboard.shared.domain.BusinessRuleException;
import org.mindrot.jbcrypt.BCrypt;

/** BCrypt-hashed password (cost 12). Never holds or exposes the raw password. */
public record HashedPassword(String hash) {

    static final int MIN_LENGTH = 8;
    static final int BCRYPT_COST = 12;

    public static HashedPassword hash(String raw) {
        if (raw == null || raw.length() < MIN_LENGTH) {
            throw new BusinessRuleException("PASSWORD_TOO_SHORT");
        }
        return new HashedPassword(BCrypt.hashpw(raw, BCrypt.gensalt(BCRYPT_COST)));
    }

    public boolean matches(String raw) {
        return raw != null && hash != null && BCrypt.checkpw(raw, hash);
    }
}
