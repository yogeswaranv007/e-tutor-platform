package com.etutor.payment;

import java.util.UUID;

interface PaymentGateway {
    boolean enabled();
    String publicKey();
    boolean checkoutSignature(String order, String payment, String signature);
    boolean webhookSignature(byte[] body, String signature);
    String order(UUID booking, int amount);
    Payment fetch(String payment);
    Refund refund(String payment, UUID refund, int amount);

    record Payment(String id, String order, int amount, String currency, String status) {}
    record Refund(String id, String payment, int amount, String status, String receipt) {}
}
