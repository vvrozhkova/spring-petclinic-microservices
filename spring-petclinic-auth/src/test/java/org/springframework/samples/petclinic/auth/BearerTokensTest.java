package org.springframework.samples.petclinic.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BearerTokensTest {

    @Test
    void extractsTokenFromAuthorizationHeader() {
        assertEquals("abc.def", BearerTokens.fromHeader("Bearer abc.def"));
        assertEquals("abc.def", BearerTokens.fromHeader("bearer   abc.def  "));
        assertEquals("abc.def", BearerTokens.fromHeader("  BEARER abc.def"));
    }

    @Test
    void returnsNullForMissingOrMalformedHeader() {
        assertNull(BearerTokens.fromHeader(null));
        assertNull(BearerTokens.fromHeader(""));
        assertNull(BearerTokens.fromHeader("Bearer"));
        assertNull(BearerTokens.fromHeader("Bearer "));
        assertNull(BearerTokens.fromHeader("Basic abc"));
        assertNull(BearerTokens.fromHeader("abc.def"));
    }
}
