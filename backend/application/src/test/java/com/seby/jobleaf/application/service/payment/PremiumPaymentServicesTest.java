package com.seby.jobleaf.application.service.payment;

import com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentNotCompletedException;
import com.seby.jobleaf.domain.exceptions.user.JobSeekerAccessException;
import com.seby.jobleaf.domain.exceptions.user.PremiumConflictException;
import com.seby.jobleaf.domain.model.payment.CheckoutResult;
import com.seby.jobleaf.domain.model.payment.CheckoutSession;
import com.seby.jobleaf.domain.model.user.JobLeafUser;
import com.seby.jobleaf.domain.model.user.RoleName;
import com.seby.jobleaf.domain.port.out.auth.UserRepositoryPort;
import com.seby.jobleaf.domain.port.out.payment.PaymentGatewayPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PremiumPaymentServicesTest {

    static final UUID USER_ID = UUID.randomUUID();
    static final String SESSION_ID = "cs_test_a1B2c3";

    static JobLeafUser user(RoleName role, boolean premium) {
        return new JobLeafUser(USER_ID, "Jane", "jane@example.com", null, role, null, null, null, premium);
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    class Start {

        @Mock
        UserRepositoryPort userRepositoryPort;
        @Mock
        PaymentGatewayPort paymentGatewayPort;
        @InjectMocks
        StartPremiumCheckoutService service;

        @Test
        @DisplayName("Should open a Stripe checkout for a job seeker with their email")
        void starts() {
            var checkout = new CheckoutSession(SESSION_ID, "https://checkout.stripe.com/c/pay/" + SESSION_ID);
            when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_JOB_SEEKER, false)));
            when(paymentGatewayPort.createPremiumCheckout(USER_ID, "jane@example.com")).thenReturn(checkout);

            assertThat(service.startPremiumCheckout(USER_ID)).isEqualTo(checkout);
        }

        @Test
        @DisplayName("Should not let anyone pay twice, nor employers pay at all")
        void refuses() {
            when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_JOB_SEEKER, true)));
            assertThatThrownBy(() -> service.startPremiumCheckout(USER_ID)).isInstanceOf(PremiumConflictException.class);

            when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_EMPLOYER, false)));
            assertThatThrownBy(() -> service.startPremiumCheckout(USER_ID)).isInstanceOf(JobSeekerAccessException.class);

            verifyNoInteractions(paymentGatewayPort);
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    class Confirm {

        @Mock
        UserRepositoryPort userRepositoryPort;
        @Mock
        PaymentGatewayPort paymentGatewayPort;
        @InjectMocks
        ConfirmPremiumPaymentService service;

        @Test
        @DisplayName("Should give Premium after Stripe confirms the user's paid checkout")
        void confirms() {
            when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_JOB_SEEKER, false)));
            when(paymentGatewayPort.findCheckout(SESSION_ID))
                    .thenReturn(new CheckoutResult(SESSION_ID, true, USER_ID, 1000, "eur"));
            when(userRepositoryPort.markPremium(USER_ID)).thenReturn(user(RoleName.ROLE_JOB_SEEKER, true));

            assertThat(service.confirmPremiumPayment(USER_ID, SESSION_ID).premium()).isTrue();
        }

        @Test
        @DisplayName("Should change nothing when the user is already premium (success page reloaded)")
        void alreadyPremium() {
            when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_JOB_SEEKER, true)));

            assertThat(service.confirmPremiumPayment(USER_ID, SESSION_ID).premium()).isTrue();
            verifyNoInteractions(paymentGatewayPort);
            verify(userRepositoryPort, never()).markPremium(any());
        }

        @Test
        @DisplayName("Should not give Premium for someone else's checkout or an unpaid one")
        void refuses() {
            when(userRepositoryPort.findById(USER_ID)).thenReturn(Optional.of(user(RoleName.ROLE_JOB_SEEKER, false)));

            when(paymentGatewayPort.findCheckout(SESSION_ID))
                    .thenReturn(new CheckoutResult(SESSION_ID, true, UUID.randomUUID(), 1000, "eur"));
            assertThatThrownBy(() -> service.confirmPremiumPayment(USER_ID, SESSION_ID))
                    .isInstanceOf(InvalidPaymentException.class);

            when(paymentGatewayPort.findCheckout(SESSION_ID))
                    .thenReturn(new CheckoutResult(SESSION_ID, false, USER_ID, 1000, "eur"));
            assertThatThrownBy(() -> service.confirmPremiumPayment(USER_ID, SESSION_ID))
                    .isInstanceOf(PaymentNotCompletedException.class);

            verify(userRepositoryPort, never()).markPremium(any());
        }
    }
}
