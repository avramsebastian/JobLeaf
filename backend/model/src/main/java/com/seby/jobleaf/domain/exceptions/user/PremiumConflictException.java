package com.seby.jobleaf.domain.exceptions.user;

import com.seby.jobleaf.domain.exceptions.domain.LocalizedException;

import java.util.UUID;

/**
 * The user already has Premium; it is a one-time purchase — maps to HTTP 409.
 */
public class PremiumConflictException extends LocalizedException {

    public static final String MESSAGE_KEY = "error.user.already.premium";

    public PremiumConflictException(UUID userId) {
        super("User " + userId + " already has Premium");
    }

    @Override
    public String getMessageKey() {
        return MESSAGE_KEY;
    }
}
