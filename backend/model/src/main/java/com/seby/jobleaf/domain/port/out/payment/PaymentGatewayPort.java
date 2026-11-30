package com.seby.jobleaf.domain.port.out.payment;

import com.seby.jobleaf.domain.model.payment.CheckoutResult;
import com.seby.jobleaf.domain.model.payment.CheckoutSession;

import java.util.UUID;

/**
 * Outbound port to the payment provider (Stripe).
 */
public interface PaymentGatewayPort {

    /**
     * Opens a hosted payment page for Premium ({@link com.seby.jobleaf.domain.model.payment.PremiumPlan}).
     *
     * @param userId stored on the checkout, so a payment can later be matched to its user
     * @param email  filled in on the payment page
     * @throws com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException if the provider can not be reached
     */
    CheckoutSession createPremiumCheckout(UUID userId, String email);

    /**
     * Reads a checkout from the provider.
     *
     * @throws com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException   if the provider does not know it
     * @throws com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException if the provider can not be reached
     */
    CheckoutResult findCheckout(String sessionId);
}
