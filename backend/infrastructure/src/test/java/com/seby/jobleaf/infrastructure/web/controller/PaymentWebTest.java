package com.seby.jobleaf.infrastructure.web.controller;

import com.seby.jobleaf.domain.exceptions.payment.PaymentNotCompletedException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException;
import com.seby.jobleaf.domain.model.payment.CheckoutSession;
import com.seby.jobleaf.domain.model.user.JobLeafUser;
import com.seby.jobleaf.domain.model.user.RoleName;
import com.seby.jobleaf.domain.port.in.payment.ConfirmPremiumPaymentUseCase;
import com.seby.jobleaf.domain.port.in.payment.StartPremiumCheckoutUseCase;
import com.seby.jobleaf.infrastructure.web.mapper.AuthWebMapper;
import com.seby.jobleaf.infrastructure.web.security.AccessTokenCookies;
import com.seby.jobleaf.infrastructure.web.security.JobLeafEmailPwdAuthenticationProvider;
import com.seby.jobleaf.infrastructure.web.security.JobLeafSecurityConfig;
import com.seby.jobleaf.infrastructure.web.security.PathsConfig;
import com.seby.jobleaf.infrastructure.web.security.ProblemDetailSecurityHandler;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The Premium payment endpoints through the real security chain, validation and mapper.
 */
@WebMvcTest(PaymentController.class)
@Import({JobLeafSecurityConfig.class, PathsConfig.class, ProblemDetailSecurityHandler.class, AccessTokenCookies.class,
        AuthWebMapper.class})
class PaymentWebTest {

    private static final String API = "application/vnd.jobleaf+json;v=1.0";
    private static final UUID USER_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final String SESSION_ID = "cs_test_a1B2c3";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecretKey jwtSigningKey;

    @MockitoBean
    private JobLeafEmailPwdAuthenticationProvider authenticationProvider;

    @MockitoBean
    private StartPremiumCheckoutUseCase startPremiumCheckoutUseCase;

    @MockitoBean
    private ConfirmPremiumPaymentUseCase confirmPremiumPaymentUseCase;

    private String bearer(String role) {
        return "Bearer " + Jwts.builder().issuer("jobleaf").subject(USER_ID.toString())
                .claim("email", "jane@example.com").claim("roles", role)
                .expiration(Date.from(Instant.now().plusSeconds(600))).signWith(jwtSigningKey).compact();
    }

    private RequestPostProcessor as(String role) {
        return request -> {
            request.addHeader("Authorization", bearer(role));
            request.setCookies(new Cookie("XSRF-TOKEN", "test-csrf-token"));
            request.addHeader("X-XSRF-TOKEN", "test-csrf-token");
            return request;
        };
    }

    @Test
    @DisplayName("Should return the Stripe payment page")
    void checkout_200() throws Exception {
        when(startPremiumCheckoutUseCase.startPremiumCheckout(USER_ID))
                .thenReturn(new CheckoutSession(SESSION_ID, "https://checkout.stripe.com/c/pay/" + SESSION_ID));

        mockMvc.perform(post("/jobleaf/payments/premium/checkout/jobseeker").accept(API).with(as("ROLE_JOB_SEEKER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutUrl").value("https://checkout.stripe.com/c/pay/" + SESSION_ID));
    }

    @Test
    @DisplayName("Should answer 502 with a general message when Stripe is not available")
    void checkout_502() throws Exception {
        when(startPremiumCheckoutUseCase.startPremiumCheckout(USER_ID))
                .thenThrow(new PaymentProviderException("Stripe rejected the secret key", null));

        mockMvc.perform(post("/jobleaf/payments/premium/checkout/jobseeker").accept(API).with(as("ROLE_JOB_SEEKER")))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("Payments are not available right now. Please try again later."));
    }

    @Test
    @DisplayName("Should confirm the payment and return the user as premium")
    void confirm_200() throws Exception {
        when(confirmPremiumPaymentUseCase.confirmPremiumPayment(USER_ID, SESSION_ID)).thenReturn(new JobLeafUser(
                USER_ID, "Jane", "jane@example.com", null, RoleName.ROLE_JOB_SEEKER, null, null, null, true));

        mockMvc.perform(post("/jobleaf/payments/premium/confirm/jobseeker").with(as("ROLE_JOB_SEEKER"))
                        .contentType(API).accept(API).content("{\"sessionId\":\"" + SESSION_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.premium").value(true));
    }

    @Test
    @DisplayName("Should answer 402 for an unpaid checkout and 400 for a malformed session id")
    void confirm_errors() throws Exception {
        when(confirmPremiumPaymentUseCase.confirmPremiumPayment(USER_ID, SESSION_ID))
                .thenThrow(new PaymentNotCompletedException(SESSION_ID));
        mockMvc.perform(post("/jobleaf/payments/premium/confirm/jobseeker").with(as("ROLE_JOB_SEEKER"))
                        .contentType(API).accept(API).content("{\"sessionId\":\"" + SESSION_ID + "\"}"))
                .andExpect(status().isPaymentRequired());

        mockMvc.perform(post("/jobleaf/payments/premium/confirm/jobseeker").with(as("ROLE_JOB_SEEKER"))
                        .contentType(API).accept(API).content("{\"sessionId\":\"not a stripe id\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should only let job seekers in, and never without the CSRF token")
    void rejected() throws Exception {
        mockMvc.perform(post("/jobleaf/payments/premium/checkout/jobseeker").accept(API).with(as("ROLE_EMPLOYER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/jobleaf/payments/premium/checkout/jobseeker").accept(API)
                        .header("Authorization", bearer("ROLE_JOB_SEEKER")))
                .andExpect(status().isForbidden());
        verify(startPremiumCheckoutUseCase, never()).startPremiumCheckout(any());
    }
}
