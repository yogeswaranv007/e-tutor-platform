package com.etutor.payment;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.assertThat;

class RazorpaySignatureTest {
    @Test
    void checksKnownHmacVectorAndRejectsChangesAndInvalidHex() {
        var body = "The quick brown fox jumps over the lazy dog".getBytes(StandardCharsets.UTF_8);
        var expected = "f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8";
        assertThat(RazorpayGateway.verify("key",body,expected)).isTrue();
        assertThat(RazorpayGateway.verify("different",body,expected)).isFalse();
        assertThat(RazorpayGateway.verify("key",body,"!".repeat(64))).isFalse();
        assertThat(RazorpayGateway.verify("",body,expected)).isFalse();
    }
}
