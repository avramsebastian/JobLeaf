package com.seby.jobleaf.infrastructure.payment;

import com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Talks to a fake Stripe ({@link MockRestServiceServer}) instead of the real one: no network, no key needed.
 */
class StripePaymentAdapterTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String SESSION_ID = "cs_test_a1B2c3";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer stripe = MockRestServiceServer.bindTo(builder).build();
    private final StripePaymentAdapter adapter =
            new StripePaymentAdapter("sk_test_key", "http://localhost:5173", builder);

    @Test
    @DisplayName("Should open a 10 EUR checkout for the user, with the key and the return URLs")
    void createPremiumCheckout() {
        stripe.expect(requestTo(StripePaymentAdapter.API_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer sk_test_key"))
                .andExpect(content().formDataContains(Map.of(
                        "mode", "payment",
                        "line_items[0][price_data][currency]", "eur",
                        "line_items[0][price_data][unit_amount]", "1000",
                        "client_reference_id", USER_ID.toString(),
                        "customer_email", "jane@example.com",
                        "success_url", "http://localhost:5173/premium/success?session_id={CHECKOUT_SESSION_ID}",
                        "cancel_url", "http://localhost:5173/premium?canceled=true")))
                .andRespond(withSuccess("{\"id\":\"" + SESSION_ID + "\",\"url\":\"https://checkout.stripe.com/c/pay/"
                        + SESSION_ID + "\",\"object\":\"checkout.session\"}", MediaType.APPLICATION_JSON));

        var checkout = adapter.createPremiumCheckout(USER_ID, "jane@example.com");

        assertThat(checkout.id()).isEqualTo(SESSION_ID);
        assertThat(checkout.checkoutUrl()).isEqualTo("https://checkout.stripe.com/c/pay/" + SESSION_ID);
        stripe.verify();
    }

    @Test
    @DisplayName("Should read payment status, user, amount and currency of a checkout")
    void findCheckout() {
        stripe.expect(requestTo(StripePaymentAdapter.API_URL + "/" + SESSION_ID))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":\"" + SESSION_ID + "\",\"payment_status\":\"paid\","
                        + "\"client_reference_id\":\"" + USER_ID + "\",\"amount_total\":1000,\"currency\":\"eur\","
                        + "\"status\":\"complete\"}", MediaType.APPLICATION_JSON));

        var result = adapter.findCheckout(SESSION_ID);

        assertThat(result.paid()).isTrue();
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.amountCents()).isEqualTo(1000);
        assertThat(result.currency()).isEqualTo("eur");
    }

    @Test
    @DisplayName("Should refuse a malformed checkout id without calling Stripe, and an id Stripe does not know")
    void unknownCheckout() {
        assertThatThrownBy(() -> adapter.findCheckout("../../v1/customers")).isInstanceOf(InvalidPaymentException.class);

        stripe.expect(requestTo(StripePaymentAdapter.API_URL + "/" + SESSION_ID))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> adapter.findCheckout(SESSION_ID)).isInstanceOf(InvalidPaymentException.class);
    }

    @Test
    @DisplayName("Should report Stripe failures, a wrong key and a missing key as provider problems")
    void providerProblems() {
        // The fake server wants every expected call before the first request
        stripe.expect(requestTo(StripePaymentAdapter.API_URL + "/" + SESSION_ID)).andRespond(withServerError());
        stripe.expect(requestTo(StripePaymentAdapter.API_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> adapter.findCheckout(SESSION_ID)).isInstanceOf(PaymentProviderException.class);
        assertThatThrownBy(() -> adapter.createPremiumCheckout(USER_ID, "jane@example.com"))
                .isInstanceOf(PaymentProviderException.class);

        var withoutKey = new StripePaymentAdapter("", "http://localhost:5173", RestClient.builder());
        assertThatThrownBy(() -> withoutKey.createPremiumCheckout(USER_ID, "jane@example.com"))
                .isInstanceOf(PaymentProviderException.class)
                .hasMessageContaining("STRIPE_SECRET_KEY");
    }
}
