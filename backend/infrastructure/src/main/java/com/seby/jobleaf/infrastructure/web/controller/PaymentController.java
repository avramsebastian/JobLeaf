package com.seby.jobleaf.infrastructure.web.controller;

import com.seby.jobleaf.apis.generated.PaymentApi;
import com.seby.jobleaf.apis.generated.model.ConfirmPremiumRequest;
import com.seby.jobleaf.apis.generated.model.PremiumCheckoutResponse;
import com.seby.jobleaf.apis.generated.model.UserResponse;
import com.seby.jobleaf.domain.port.in.payment.ConfirmPremiumPaymentUseCase;
import com.seby.jobleaf.domain.port.in.payment.StartPremiumCheckoutUseCase;
import com.seby.jobleaf.infrastructure.web.mapper.AuthWebMapper;
import com.seby.jobleaf.infrastructure.web.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * REST adapter implementing generated {@link PaymentApi}: buying Premium with Stripe Checkout.
 * <p>
 * The security filter chain requires ROLE_JOB_SEEKER ({@code jobSeekerPaths}) and a CSRF token. The user always comes
 * from the token, so a payment can only ever make the logged-in user premium.
 */
@RestController
@RequiredArgsConstructor
public class PaymentController implements PaymentApi {

    private final StartPremiumCheckoutUseCase startPremiumCheckoutUseCase;
    private final ConfirmPremiumPaymentUseCase confirmPremiumPaymentUseCase;
    private final AuthWebMapper authWebMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public ResponseEntity<PremiumCheckoutResponse> startPremiumCheckout() {
        var checkout = startPremiumCheckoutUseCase.startPremiumCheckout(AuthenticatedUser.current().id());
        return ResponseEntity.ok(new PremiumCheckoutResponse(URI.create(checkout.checkoutUrl())));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ResponseEntity<UserResponse> confirmPremiumPayment(ConfirmPremiumRequest request) {
        var user = confirmPremiumPaymentUseCase.confirmPremiumPayment(AuthenticatedUser.current().id(),
                request.getSessionId());
        return ResponseEntity.ok(authWebMapper.toUserResponse(user));
    }
}
