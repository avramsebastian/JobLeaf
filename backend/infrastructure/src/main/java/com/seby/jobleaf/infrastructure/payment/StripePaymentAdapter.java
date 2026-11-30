package com.seby.jobleaf.infrastructure.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException;
import com.seby.jobleaf.domain.model.payment.CheckoutResult;
import com.seby.jobleaf.domain.model.payment.CheckoutSession;
import com.seby.jobleaf.domain.model.payment.PremiumPlan;
import com.seby.jobleaf.domain.port.out.payment.PaymentGatewayPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Secondary adapter implementing {@link PaymentGatewayPort} with Stripe Checkout, through Stripe's REST API.
 * <p>
 * Stripe hosts the payment page, so card numbers never reach JobLeaf. Two calls are enough:
 * <ol>
 *     <li>{@code POST /v1/checkout/sessions} opens a payment page for 10 EUR and returns its URL.</li>
 *     <li>{@code GET /v1/checkout/sessions/{id}} tells, after the user came back, whether it was paid.</li>
 * </ol>
 * The secret key (sk_test_... in test mode) comes from the STRIPE_SECRET_KEY environment variable.
 */
@Slf4j
@Component
public class StripePaymentAdapter implements PaymentGatewayPort {

    static final String API_URL = "https://api.stripe.com/v1/checkout/sessions";
    // Stripe checkout ids look like cs_test_a1B2c3...; anything else is refused before it is put into the URL
    private static final Pattern SESSION_ID = Pattern.compile("^cs_[A-Za-z0-9_]{1,250}$");
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final String secretKey;
    private final String frontendUrl;
    private final RestClient restClient;

    @Autowired
    public StripePaymentAdapter(@Value("${jobleaf.stripe.secret-key:}") String secretKey,
                                @Value("${jobleaf.frontend.url}") String frontendUrl) {
        this(secretKey, frontendUrl, RestClient.builder().requestFactory(timeouts()));
    }

    StripePaymentAdapter(String secretKey, String frontendUrl, RestClient.Builder restClientBuilder) {
        this.secretKey = secretKey;
        this.frontendUrl = frontendUrl;
        this.restClient = restClientBuilder.build();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public CheckoutSession createPremiumCheckout(UUID userId, String email) {
        String key = requireSecretKey();
        // Stripe reads its parameters as a form; nested values are written with brackets
        var form = new LinkedMultiValueMap<String, String>();
        form.add("mode", "payment");
        form.add("line_items[0][quantity]", "1");
        form.add("line_items[0][price_data][currency]", PremiumPlan.CURRENCY);
        form.add("line_items[0][price_data][unit_amount]", String.valueOf(PremiumPlan.PRICE_CENTS));
        form.add("line_items[0][price_data][product_data][name]", PremiumPlan.PRODUCT_NAME);
        // Ties the payment to the user: checked again when the payment is confirmed
        form.add("client_reference_id", userId.toString());
        form.add("customer_email", email);
        // Stripe replaces {CHECKOUT_SESSION_ID} with the real id when it sends the user back
        form.add("success_url", frontendUrl + "/premium/success?session_id={CHECKOUT_SESSION_ID}");
        form.add("cancel_url", frontendUrl + "/premium?canceled=true");

        StripeSession session = call(() -> restClient.post()
                .uri(API_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + key)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(StripeSession.class));
        if (session == null || session.id() == null || session.url() == null) {
            throw new PaymentProviderException("Stripe returned no checkout page", null);
        }
        return new CheckoutSession(session.id(), session.url());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public CheckoutResult findCheckout(String sessionId) {
        if (sessionId == null || !SESSION_ID.matcher(sessionId).matches()) {
            throw new InvalidPaymentException("Unknown payment");
        }
        String key = requireSecretKey();
        StripeSession session = call(() -> restClient.get()
                .uri(API_URL + "/{id}", sessionId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + key)
                .retrieve()
                .body(StripeSession.class));
        if (session == null) {
            throw new PaymentProviderException("Stripe returned an empty answer", null);
        }
        return new CheckoutResult(
                session.id(),
                "paid".equals(session.paymentStatus()),
                parseUserId(session.clientReferenceId()),
                session.amountTotal() == null ? 0 : session.amountTotal(),
                session.currency());
    }

    /**
     * Stripe answers 4xx for an unknown checkout id (a wrong request), 401 for a wrong key (our setup), and anything
     * else means Stripe or the network failed.
     */
    private static StripeSession call(Supplier<StripeSession> request) {
        try {
            return request.get();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 401) {
                throw new PaymentProviderException("Stripe rejected the secret key", e);
            }
            log.info("Stripe refused the request: {}", e.getStatusCode());
            throw new InvalidPaymentException("Unknown payment");
        } catch (RestClientException e) {
            throw new PaymentProviderException("Stripe could not be reached", e);
        }
    }

    private String requireSecretKey() {
        if (secretKey == null || secretKey.isBlank()) {
            throw new PaymentProviderException("Payments are not configured (STRIPE_SECRET_KEY is missing)", null);
        }
        return secretKey;
    }

    private static UUID parseUserId(String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static SimpleClientHttpRequestFactory timeouts() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }

    /**
     * The fields of Stripe's Checkout Session object that JobLeaf needs; Stripe sends many more.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record StripeSession(
            String id,
            String url,
            @JsonProperty("payment_status") String paymentStatus,
            @JsonProperty("client_reference_id") String clientReferenceId,
            @JsonProperty("amount_total") Long amountTotal,
            String currency
    ) {
    }
}
