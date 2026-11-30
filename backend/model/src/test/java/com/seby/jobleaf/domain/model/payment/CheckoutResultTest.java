package com.seby.jobleaf.domain.model.payment;

import com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentNotCompletedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CheckoutResultTest {

    private static final UUID USER_ID = UUID.randomUUID();

    @Test
    @DisplayName("Should accept a paid 10 EUR checkout of the same user")
    void accepts() {
        var checkout = new CheckoutResult("cs_test_1", true, USER_ID, 1000, "eur");
        assertThatCode(() -> checkout.checkIsPremiumPaymentOf(USER_ID)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Should refuse someone else's checkout, a checkout not opened by JobLeaf, and another amount")
    void refusesOtherPayments() {
        assertThatThrownBy(() -> new CheckoutResult("cs_test_1", true, UUID.randomUUID(), 1000, "eur")
                .checkIsPremiumPaymentOf(USER_ID))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessage("This payment does not belong to your account");
        assertThatThrownBy(() -> new CheckoutResult("cs_test_1", true, null, 1000, "eur")
                .checkIsPremiumPaymentOf(USER_ID))
                .isInstanceOf(InvalidPaymentException.class);
        assertThatThrownBy(() -> new CheckoutResult("cs_test_1", true, USER_ID, 100, "eur")
                .checkIsPremiumPaymentOf(USER_ID))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessage("This payment is not a Premium purchase");
        assertThatThrownBy(() -> new CheckoutResult("cs_test_1", true, USER_ID, 1000, "usd")
                .checkIsPremiumPaymentOf(USER_ID))
                .isInstanceOf(InvalidPaymentException.class);
    }

    @Test
    @DisplayName("Should refuse an unpaid checkout")
    void refusesUnpaid() {
        assertThatThrownBy(() -> new CheckoutResult("cs_test_1", false, USER_ID, 1000, "eur")
                .checkIsPremiumPaymentOf(USER_ID))
                .isInstanceOf(PaymentNotCompletedException.class);
    }
}
