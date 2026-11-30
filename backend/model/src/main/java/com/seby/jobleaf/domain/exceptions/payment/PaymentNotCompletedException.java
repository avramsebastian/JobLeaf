package com.seby.jobleaf.domain.exceptions.payment;

import com.seby.jobleaf.domain.exceptions.domain.LocalizedException;

/**
 * The Stripe checkout exists but was not paid (yet) — maps to HTTP 402 Payment Required.
 */
public class PaymentNotCompletedException extends LocalizedException {

    public static final String MESSAGE_KEY = "error.payment.not.completed";

    public PaymentNotCompletedException(String sessionId) {
        super("The payment " + sessionId + " is not completed");
    }

    @Override
    public String getMessageKey() {
        return MESSAGE_KEY;
    }
}
