package com.seby.jobleaf.domain.exceptions.payment;

import com.seby.jobleaf.domain.exceptions.domain.LocalizedException;

/**
 * The payment provider (Stripe) could not be reached or is not configured — maps to HTTP 502 Bad Gateway.
 */
public class PaymentProviderException extends LocalizedException {

    public static final String MESSAGE_KEY = "error.payment.provider";

    public PaymentProviderException(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public String getMessageKey() {
        return MESSAGE_KEY;
    }
}
