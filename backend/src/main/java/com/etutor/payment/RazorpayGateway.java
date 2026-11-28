package com.etutor.payment;

import com.etutor.common.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Component
class RazorpayGateway implements PaymentGateway {
    private final String key;
    private final String secret;
    private final String webhookSecret;
    private final RestClient client;

    RazorpayGateway(@Value("${app.razorpay.key-id:}") String key,
                    @Value("${app.razorpay.key-secret:}") String secret,
                    @Value("${app.razorpay.webhook-secret:}") String webhookSecret,
                    @Value("${app.razorpay.mode:test}") String mode) {
        if (!mode.equals("test") && !mode.equals("live")) throw new IllegalArgumentException("Unknown Razorpay mode");
        if (!key.isBlank() && !key.startsWith("rzp_" + mode + "_")) {
            throw new IllegalArgumentException("Razorpay key does not match configured mode");
        }
        this.key = key.equals("rzp_test_replace_me") ? "" : key;
        this.secret = secret.equals("replace_me") ? "" : secret;
        this.webhookSecret = webhookSecret.equals("replace_me") ? "" : webhookSecret;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build());
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.client = RestClient.builder().baseUrl("https://api.razorpay.com/v1").requestFactory(factory)
                .defaultHeaders(headers -> headers.setBasicAuth(key, secret)).build();
    }

    public boolean enabled() { return !key.isBlank() && !secret.isBlank() && !webhookSecret.isBlank(); }
    public String publicKey() { return key; }

    public boolean checkoutSignature(String order, String payment, String signature) {
        return verify(secret, (order + "|" + payment).getBytes(StandardCharsets.UTF_8), signature);
    }

    public boolean webhookSignature(byte[] body, String signature) { return verify(webhookSecret, body, signature); }

    static boolean verify(String secret, byte[] body, String signature) {
        if (secret.isBlank() || signature == null || signature.length() != 64) return false;
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(signature));
        } catch (IllegalArgumentException ex) {
            return false;
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC is unavailable", ex);
        }
    }

    public String order(UUID booking, int amount) {
        requireEnabled();
        try {
            // Recover an order whose response was lost using its deterministic receipt.
            var candidates = client.get().uri(builder -> builder.path("/orders")
                    .queryParam("receipt", booking.toString()).queryParam("count", 2).build())
                    .retrieve().body(JsonNode.class);
            var items = candidates.path("items");
            if (items.size() > 1) throw unavailable();
            var result = items.isEmpty() ? client.post().uri("/orders").body(Map.of(
                    "amount", amount, "currency", "INR", "receipt", booking.toString(),
                    "partial_payment", false)).retrieve().body(JsonNode.class) : items.get(0);
            if (!booking.toString().equals(result.path("receipt").asString())
                    || amount != result.path("amount").asInt() || !"INR".equals(result.path("currency").asString())
                    || !result.path("id").asString().matches("order_[A-Za-z0-9]{1,64}")) throw unavailable();
            return result.path("id").asString();
        } catch (RestClientException ex) {
            throw unavailable();
        }
    }

    public Payment fetch(String id) {
        requireEnabled();
        try {
            return payment(client.get().uri("/payments/{id}", id).retrieve().body(JsonNode.class));
        } catch (RestClientException ex) { throw unavailable(); }
    }

    public Refund refund(String payment, UUID refund, int amount) {
        requireEnabled();
        try {
            return refundEntity(client.post().uri("/payments/{id}/refund", payment)
                    .header("X-Refund-Idempotency", refund.toString())
                    .body(Map.of("amount", amount, "receipt", refund.toString(), "speed", "normal"))
                    .retrieve().body(JsonNode.class));
        } catch (RestClientException ex) { throw unavailable(); }
    }

    static Payment payment(JsonNode node) {
        return new Payment(node.path("id").asString(), node.path("order_id").asString(),
                node.path("amount").asInt(), node.path("currency").asString(), node.path("status").asString());
    }

    static Refund refundEntity(JsonNode node) {
        return new Refund(node.path("id").asString(), node.path("payment_id").asString(), node.path("amount").asInt(),
                node.path("status").asString(), node.path("receipt").asString());
    }

    private void requireEnabled() { if (!enabled()) throw unavailable(); }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Checkout unavailable", "The payment provider is unavailable. Try again shortly.");
    }
}
