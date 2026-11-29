package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LspBannerTest {

    @Test
    void stdioBannerNamesTheTransportAndHasNoPort() {
        String b = LspBanner.text(null, 0);
        assertTrue(b.contains("Transport : stdio"), b);
        assertFalse(b.contains("Port"), b);
    }

    @Test
    void tcpBannerShowsHostPortAndListeningAddress() {
        String b = LspBanner.text("127.0.0.1", 2087);
        assertTrue(b.contains("Transport : tcp") && b.contains("Host      : 127.0.0.1")
                && b.contains("Port      : 2087") && b.contains("127.0.0.1:2087"), b);
    }

    @Test
    void bannerShowsProductVersionJavaAndProcess() {
        String b = LspBanner.text(null, 0);
        assertTrue(b.startsWith("JGoldie v") && b.contains("goldie-lsp") && b.contains("Java") && b.contains("pid "), b);
    }
}
