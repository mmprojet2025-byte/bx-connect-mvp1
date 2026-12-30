package com.bxjeunes.bx_connect.controller;

import com.bxjeunes.bx_connect.entity.StatutPaiement;
import com.bxjeunes.bx_connect.repository.SoutienFinancierRepository;
import com.bxjeunes.bx_connect.service.StripeService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/** Activity UI facade only; payment execution stays in the existing provider services. */
@RestController
@RequestMapping("/api/activites")
public class ActivityPaymentController {
    private final ObjectProvider<StripeService> stripe;
    private final SoutienFinancierRepository payments;
    public ActivityPaymentController(ObjectProvider<StripeService> stripe, SoutienFinancierRepository payments) {
        this.stripe = stripe; this.payments = payments;
    }
    @GetMapping("paiement-options")
    public Map<String, Boolean> options() {
        return Map.of("STRIPE", stripe.getIfAvailable() != null);
    }
    @PostMapping("/{id}/paiement/annuler")
    @PreAuthorize("hasRole('MEMBRE')")
    public void cancel(@PathVariable Long id, Authentication auth) throws Exception {
        var payment = payments.findByActiviteId(id).stream()
                .filter(p -> p.getDonateur().getEmail().equals(auth.getName()) && p.getStatutPaiement() == StatutPaiement.EN_ATTENTE)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Aucun paiement en attente."));
        // Historical payments from a removed provider are never changed without a provider check.
        if (!"STRIPE".equals(payment.getFournisseur()))
            throw new IllegalArgumentException(
                    "Ce paiement a été créé avec un moyen de paiement qui n'est plus disponible. Contactez l'organisateur.");
        stripe.getObject().annulerPaiementActivite(payment.getId());
    }
}
