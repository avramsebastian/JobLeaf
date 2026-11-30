package com.seby.jobleaf.application.service.payment;

import com.seby.jobleaf.domain.exceptions.user.UserNotFoundException;
import com.seby.jobleaf.domain.model.payment.CheckoutSession;
import com.seby.jobleaf.domain.model.user.JobLeafUser;
import com.seby.jobleaf.domain.port.in.payment.StartPremiumCheckoutUseCase;
import com.seby.jobleaf.domain.port.out.auth.UserRepositoryPort;
import com.seby.jobleaf.domain.port.out.payment.PaymentGatewayPort;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.UUID;

/**
 * Application service implementing {@link StartPremiumCheckoutUseCase}.
 * <p>
 * No transaction: nothing is written here. Premium is only given after the payment is confirmed.
 */
@Service
@RequiredArgsConstructor
public class StartPremiumCheckoutService implements StartPremiumCheckoutUseCase {

    private static final Logger log = LoggerFactory.getLogger(StartPremiumCheckoutService.class);

    private final UserRepositoryPort userRepositoryPort;
    private final PaymentGatewayPort paymentGatewayPort;

    /**
     * {@inheritDoc}
     */
    @Override
    public CheckoutSession startPremiumCheckout(UUID userId) {
        Objects.requireNonNull(userId, "userId");
        JobLeafUser user = userRepositoryPort.findById(userId).orElseThrow(() -> UserNotFoundException.byId(userId));
        // Only job seekers, and nobody pays twice for a one-time purchase
        user.checkCanBuyPremium();

        CheckoutSession checkout = paymentGatewayPort.createPremiumCheckout(userId, user.email());
        log.info("User {} started the Premium checkout {}", userId, checkout.id());
        return checkout;
    }
}
