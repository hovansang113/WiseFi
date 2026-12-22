package com.wisefi.api.class_management.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class QrCodeGeneratorTests {
    @Test
    void generatesSvgQrDataUriForInviteLink() {
        String dataUri = new QrCodeGenerator().asDataUri("http://localhost:5174/join?code=ABCD2345");

        assertTrue(dataUri.startsWith("data:image/svg+xml;base64,"));
        String svg = new String(Base64.getDecoder().decode(dataUri.substring(dataUri.indexOf(',') + 1)), StandardCharsets.UTF_8);
        assertTrue(svg.startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\""));
        assertTrue(svg.contains("<path fill=\"black\""));
    }
}
