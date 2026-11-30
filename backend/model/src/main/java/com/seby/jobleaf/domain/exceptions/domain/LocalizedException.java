package com.seby.jobleaf.domain.exceptions.domain;

/**
 * Base class for all domain exceptions that carry an i18n message key.
 */
public abstract class LocalizedException extends RuntimeException {

    protected LocalizedException(String fallbackMessage) {
        super(fallbackMessage);
    }

    /**
     * Keeps the original error (e.g. a failed call to an outside service), so the logs show what went wrong.
     */
    protected LocalizedException(String fallbackMessage, Throwable cause) {
        super(fallbackMessage, cause);
    }

    public abstract String getMessageKey();

    public Object[] getArgs() {
        return new Object[0];
    }
}
