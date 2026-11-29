package com.seby.jobleaf.domain.port.in.payment;

import com.seby.jobleaf.domain.model.user.JobLeafUser;

import java.util.UUID;

/**
 * Inbound port for turning on Premium after the payment page sent the job seeker back.
 */
public interface ConfirmPremiumPaymentUseCase {

    /**
     * Checks the payment with the provider and, if it is this user's paid Premium purchase, gives them Premium.
     * Confirming again (e.g. reloading the success page) changes nothing.
     *
     * @param userId    the logged-in user
     * @param sessionId the checkout id the payment page sent back
     * @return the user, now with Premium
     * @throws com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException      not this user's Premium payment
     * @throws com.seby.jobleaf.domain.exceptions.payment.PaymentNotCompletedException  not paid
     * @throws com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException     Stripe can not be reached
     */
    JobLeafUser confirmPremiumPayment(UUID userId, String sessionId);
}
