package com.booking.tourbookingplatform.util;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VnPayUtilTest {

    private static final String SECRET = "TEST_VNPAY_SECRET_KEY";

    @Test
    void buildSignedQueryAndVerifySignature_succeedsForValidParamsAndFailsWhenTampered() {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", "DEMO_TMN");
        params.put("vnp_Amount", "400000000");
        params.put("vnp_TxnRef", "BK123456_1000");
        params.put("vnp_OrderInfo", "Thanh toan don dat tour BK123456");

        String signedQuery = VnPayUtil.buildSignedQuery(params, SECRET);
        assertThat(signedQuery).contains("vnp_SecureHash=");

        String expectedHash = VnPayUtil.hmacSHA512(SECRET, VnPayUtil.buildHashData(params));
        Map<String, String> callbackParams = new HashMap<>(params);
        callbackParams.put("vnp_SecureHash", expectedHash);
        callbackParams.put("vnp_SecureHashType", "SHA512");

        assertThat(VnPayUtil.verifySignature(callbackParams, SECRET)).isTrue();

        callbackParams.put("vnp_Amount", "100");
        assertThat(VnPayUtil.verifySignature(callbackParams, SECRET)).isFalse();
    }

    @Test
    void verifySignature_returnsFalseWhenMissingHash() {
        Map<String, String> params = Map.of("vnp_TxnRef", "BK123456_1000");
        assertThat(VnPayUtil.verifySignature(params, SECRET)).isFalse();
    }

    @Test
    void getClientIp_normalizesIpv6LocalhostAndUsesXForwardedFor() {
        MockHttpServletRequest ipv6Request = new MockHttpServletRequest();
        ipv6Request.setRemoteAddr("0:0:0:0:0:0:0:1");
        assertThat(VnPayUtil.getClientIp(ipv6Request)).isEqualTo("127.0.0.1");

        MockHttpServletRequest shortIpv6Request = new MockHttpServletRequest();
        shortIpv6Request.setRemoteAddr("::1");
        assertThat(VnPayUtil.getClientIp(shortIpv6Request)).isEqualTo("127.0.0.1");

        MockHttpServletRequest forwardedRequest = new MockHttpServletRequest();
        forwardedRequest.addHeader("X-Forwarded-For", "203.0.113.10, 10.0.0.1");
        assertThat(VnPayUtil.getClientIp(forwardedRequest)).isEqualTo("203.0.113.10");
    }
}
