package com.bxjeunes.bx_connect.controller;

import com.bxjeunes.bx_connect.entity.*;
import com.bxjeunes.bx_connect.repository.SoutienFinancierRepository;
import com.bxjeunes.bx_connect.service.StripeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ActivityPaymentControllerTest {
    @SuppressWarnings("unchecked")
    private final ObjectProvider<StripeService> provider = mock(ObjectProvider.class);
    private final StripeService stripe = mock(StripeService.class);
    private final SoutienFinancierRepository payments = mock(SoutienFinancierRepository.class);
    private final ActivityPaymentController controller = new ActivityPaymentController(provider, payments);
    private final UsernamePasswordAuthenticationToken owner =
            new UsernamePasswordAuthenticationToken("owner@test.invalid", "unused");

    @Test
    void onlyStripeIsOfferedAndFollowsItsFeatureFlag() {
        assertThat(controller.options()).isEqualTo(Map.of("STRIPE", false));
        when(provider.getIfAvailable()).thenReturn(stripe);
        assertThat(controller.options()).isEqualTo(Map.of("STRIPE", true));
    }

    @Test
    void pendingStripePaymentIsCancelledThroughStripe() throws Exception {
        pending("STRIPE");
        when(provider.getObject()).thenReturn(stripe);
        controller.cancel(2L, owner);
        verify(stripe).annulerPaiementActivite(3L);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "PAYPAL")
    void historicalPaymentFromAnotherProviderIsRefusedAndLeftUnchanged(String fournisseur) {
        var payment = pending(fournisseur);
        assertThatThrownBy(() -> controller.cancel(2L, owner))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("plus disponible");
        assertThat(payment.getStatutPaiement()).isEqualTo(StatutPaiement.EN_ATTENTE);
        verify(payments, never()).save(any());
        verifyNoInteractions(provider, stripe);
    }

    private SoutienFinancier pending(String fournisseur) {
        var user = new User(); user.setEmail("owner@test.invalid");
        var payment = new SoutienFinancier(); payment.setId(3L); payment.setDonateur(user);
        payment.setFournisseur(fournisseur);
        when(payments.findByActiviteId(2L)).thenReturn(List.of(payment));
        return payment;
    }
}
