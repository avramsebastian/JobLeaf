package com.seby.jobleaf.domain.model.payment;

/**
 * A payment page opened at the payment provider for one purchase.
 *
 * @param id          the provider's id of the checkout (Stripe: {@code cs_...}), used later to check the payment
 * @param checkoutUrl the hosted payment page the browser is sent to
 */
public record CheckoutSession(String id, String checkoutUrl) {
}
