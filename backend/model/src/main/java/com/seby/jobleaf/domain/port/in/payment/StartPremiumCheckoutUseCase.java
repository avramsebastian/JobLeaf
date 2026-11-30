package com.seby.jobleaf.domain.port.in.payment;

import com.seby.jobleaf.domain.model.payment.CheckoutSession;

import java.util.UUID;

/**
 * Inbound port for a job seeker starting the Premium purchase.
 */
public interface StartPremiumCheckoutUseCase {

    /**
     * @param userId the logged-in user
     * @return the payment page to send the browser to
     * @throws com.seby.jobleaf.domain.exceptions.user.JobSeekerAccessException  if the user is not a job seeker
     * @throws com.seby.jobleaf.domain.exceptions.user.PremiumConflictException  if the user already has Premium
     * @throws com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException if Stripe can not be reached
     */
    CheckoutSession startPremiumCheckout(UUID userId);
}
