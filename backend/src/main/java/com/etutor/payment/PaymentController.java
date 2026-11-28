package com.etutor.payment;

import com.etutor.auth.security.JwtUserPrincipal;
import com.etutor.common.exception.ApiException;
import com.etutor.user.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.io.IOException;

@RestController
@RequestMapping("/api/v1")
class PaymentController {
    private final Payments payments;

    PaymentController(Payments payments) { this.payments = payments; }

    record OrderRequest(@NotNull UUID bookingId) {}
    record VerifyRequest(@NotNull @Pattern(regexp="order_[A-Za-z0-9]{1,64}") String orderId,
                         @NotNull @Pattern(regexp="pay_[A-Za-z0-9]{1,64}") String paymentId,
                         @NotBlank @Size(max=64) String signature) {}
    record RefundRequest(@NotBlank @Size(max=300) String reason) {}
    record Approval(@Positive int amountPaise) {}

    @PostMapping("/payments/orders")
    @PreAuthorize("hasRole('STUDENT')")
    Payments.Checkout order(@AuthenticationPrincipal JwtUserPrincipal user, @Valid @RequestBody OrderRequest request) {
        return payments.order(request.bookingId(), user.id());
    }

    @PostMapping("/payments/verify")
    @PreAuthorize("hasRole('STUDENT')")
    Map<String,String> verify(@AuthenticationPrincipal JwtUserPrincipal user, @Valid @RequestBody VerifyRequest request) {
        return Map.of("status", payments.verify(user.id(), request.orderId(), request.paymentId(), request.signature()));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('STUDENT','TUTOR')")
    Payments.Ledger ledger(@AuthenticationPrincipal JwtUserPrincipal user, @RequestParam(required=false) UUID bookingId,
                           @RequestParam(defaultValue="0") int page) {
        return payments.ledger(user.id(), user.role() == Role.TUTOR, bookingId, page);
    }

    @PostMapping("/payments/bookings/{id}/refund-requests")
    @PreAuthorize("hasRole('STUDENT')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void request(@AuthenticationPrincipal JwtUserPrincipal user, @PathVariable UUID id,
                 @RequestHeader("Idempotency-Key") UUID key, @Valid @RequestBody RefundRequest request) {
        payments.requestRefund(user.id(), id, key, request.reason());
    }

    @GetMapping("/payments/refunds/requests")
    @PreAuthorize("hasRole('ADMIN')")
    List<Map<String,Object>> refundRequests(@RequestParam(defaultValue="0") int page) {
        return payments.refundRequests(page);
    }

    @PostMapping("/payments/refunds/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void approve(@AuthenticationPrincipal JwtUserPrincipal admin, @PathVariable UUID id, @Valid @RequestBody Approval approval) {
        payments.approve(admin.id(), id, approval.amountPaise());
    }

    @PostMapping("/webhooks/razorpay")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void webhook(@RequestHeader("X-Razorpay-Event-Id") String id, @RequestHeader("X-Razorpay-Signature") String signature,
                 HttpServletRequest request) throws IOException {
        byte[] body = request.getInputStream().readNBytes(262145);
        if (body.length > 262144) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Webhook too large", "Webhook payload is too large.");
        payments.webhook(id, body, signature);
    }

    @Scheduled(fixedDelayString="${app.razorpay.refund-worker-ms:15000}", initialDelayString="${app.razorpay.refund-worker-ms:15000}")
    void refundWorker() { payments.sendRefund(); }
}
