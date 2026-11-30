package com.seby.jobleaf.domain.exceptions.payment;

import com.seby.jobleaf.domain.exceptions.domain.LocalizedException;

/**
 * The payment can not count for this user: unknown, made by someone else, or not the Premium price — maps to HTTP 400.
 */
public class InvalidPaymentException extends LocalizedException {

    public static final String MESSAGE_KEY = "error.payment.invalid";

    public InvalidPaymentException(String message) {
        super(message);
    }

    @Override
    public String getMessageKey() {
        return MESSAGE_KEY;
    }
}
