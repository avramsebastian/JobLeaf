package com.seby.jobleaf.domain.model.payment;

/**
 * What Premium costs: one payment of 10 euro. Amounts are in cents, like Stripe counts them (10.00 EUR = 1000).
 */
public final class PremiumPlan {

    public static final String PRODUCT_NAME = "JobLeaf Premium";
    public static final long PRICE_CENTS = 1000;
    public static final String CURRENCY = "eur";

    private PremiumPlan() {
    }
}
