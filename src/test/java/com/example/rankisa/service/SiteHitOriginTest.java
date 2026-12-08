package com.example.rankisa.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

class SiteHitOriginTest {
    @Test
    void treatsLoopbackAndPrivateAddressesAsLocal() {
        Assertions.assertTrue(localRequest("127.0.0.1"));
        Assertions.assertTrue(localRequest("::1"));
        Assertions.assertTrue(localRequest("192.168.1.20"));
        Assertions.assertTrue(localRequest("10.0.0.4"));
    }

    @Test
    void treatsPublicVisitorsAsExternal() {
        Assertions.assertFalse(localRequest("203.0.113.8"));
    }

    @Test
    void usesForwardedClientAddressOnlyFromALocalProxy() {
        MockHttpServletRequest proxied = request("127.0.0.1");
        proxied.addHeader("X-Forwarded-For", "203.0.113.8, 10.0.0.2");
        Assertions.assertFalse(SiteHitOrigin.isLocal(proxied, List.of()));

        MockHttpServletRequest direct = request("203.0.113.8");
        direct.addHeader("X-Forwarded-For", "127.0.0.1");
        Assertions.assertFalse(SiteHitOrigin.isLocal(direct, List.of()));
    }

    @Test
    void treatsConfiguredAddressesAsLocal() {
        MockHttpServletRequest request = request("203.0.113.8");
        Assertions.assertTrue(SiteHitOrigin.isLocal(request, List.of("203.0.113.8")));
    }

    private static boolean localRequest(String remoteAddress) {
        return SiteHitOrigin.isLocal(request(remoteAddress), List.of());
    }

    private static MockHttpServletRequest request(String remoteAddress) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddress);
        request.setServerName("rankisa.example");
        return request;
    }
}
