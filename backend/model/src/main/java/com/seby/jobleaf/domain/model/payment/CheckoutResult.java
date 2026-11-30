package com.seby.jobleaf.domain.model.payment;

import com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentNotCompletedException;

import java.util.UUID;

/**
 * What the payment provider says about a checkout, read from the provider itself (never from the browser).
 *
 * @param userId      the user the checkout was opened for, or null if it was not opened by JobLeaf
 * @param amountCents the amount charged, in cents
 */
public record CheckoutResult(String sessionId, boolean paid, UUID userId, long amountCents, String currency) {

    /**
     * The checkout only counts as a Premium purchase of this user if it is theirs, for the Premium price, and paid.
     *
     * @throws InvalidPaymentException      if it belongs to another user or is not the Premium price
     * @throws PaymentNotCompletedException if it was not paid
     */
    public void checkIsPremiumPaymentOf(UUID expectedUserId) {
        if (!expectedUserId.equals(userId)) {
            throw new InvalidPaymentException("This payment does not belong to your account");
        }
        if (amountCents != PremiumPlan.PRICE_CENTS || !PremiumPlan.CURRENCY.equalsIgnoreCase(currency)) {
            throw new InvalidPaymentException("This payment is not a Premium purchase");
        }
        if (!paid) {
            throw new PaymentNotCompletedException(sessionId);
        }
    }
}
