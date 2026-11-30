package com.seby.jobleaf.application.service.payment;

import com.seby.jobleaf.domain.exceptions.user.UserNotFoundException;
import com.seby.jobleaf.domain.model.payment.CheckoutResult;
import com.seby.jobleaf.domain.model.user.JobLeafUser;
import com.seby.jobleaf.domain.port.in.payment.ConfirmPremiumPaymentUseCase;
import com.seby.jobleaf.domain.port.out.auth.UserRepositoryPort;
import com.seby.jobleaf.domain.port.out.payment.PaymentGatewayPort;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

/**
 * Application service implementing {@link ConfirmPremiumPaymentUseCase}.
 * <p>
 * The browser only sends the checkout id; whether it was paid, by whom and how much is always asked from Stripe
 * itself. So changing the address bar or the request can never give someone Premium without paying.
 */
@Service
@RequiredArgsConstructor
public class ConfirmPremiumPaymentService implements ConfirmPremiumPaymentUseCase {

    private static final Logger log = LoggerFactory.getLogger(ConfirmPremiumPaymentService.class);

    private final UserRepositoryPort userRepositoryPort;
    private final PaymentGatewayPort paymentGatewayPort;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public JobLeafUser confirmPremiumPayment(UUID userId, String sessionId) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(sessionId, "sessionId");
        JobLeafUser user = userRepositoryPort.findById(userId).orElseThrow(() -> UserNotFoundException.byId(userId));
        user.checkIsJobSeeker();

        // Reloading the success page confirms again: nothing more to do
        if (user.premium()) {
            log.info("User {} already has Premium, checkout {} changes nothing", userId, sessionId);
            return user;
        }

        CheckoutResult checkout = paymentGatewayPort.findCheckout(sessionId);
        // Must be this user's checkout, for the Premium price, and paid
        checkout.checkIsPremiumPaymentOf(userId);

        JobLeafUser premiumUser = userRepositoryPort.markPremium(userId);
        log.info("User {} bought Premium (checkout {}, {} {})", userId, sessionId, checkout.amountCents(),
                checkout.currency());
        return premiumUser;
    }
}
