package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class FileValidationServiceTest {
    private final FileValidationService validation = new FileValidationService();

    @Test
    void acceptsPdfWhenExtensionMimeAndContentAgree() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "offer.pdf", "application/pdf",
                "%PDF-1.7\nbody".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        FileValidationService.ValidatedFile result = validation.validate(file, 1024);
        assertEquals("raw", result.resourceType());
        assertEquals("application/pdf", result.mimeType());
    }

    @Test
    void rejectsMimeMismatchAndOversizeFiles() {
        MockMultipartFile mismatch = new MockMultipartFile("file", "photo.png", "image/jpeg",
                new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a});
        assertThrows(IllegalArgumentException.class, () -> validation.validate(mismatch, 1024));
        MockMultipartFile tooLarge = new MockMultipartFile("file", "offer.pdf", "application/pdf",
                "%PDF-1.7\nbody".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        assertThrows(IllegalArgumentException.class, () -> validation.validate(tooLarge, 4));
    }

    @Test
    void rejectsContentThatDoesNotMatchTheFileExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "fake.pdf", "application/pdf",
                "not a pdf".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        assertThrows(IllegalArgumentException.class, () -> validation.validate(file, 1024));
    }

    @Test
    void acceptsSimpleSvgAndRejectsActiveSvgContent() {
        MockMultipartFile safe = new MockMultipartFile("file", "logo.svg", "image/svg+xml",
                "<svg xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"1\" height=\"1\"/></svg>"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        MockMultipartFile unsafe = new MockMultipartFile("file", "logo.svg", "image/svg+xml",
                "<svg><script>alert(1)</script></svg>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> validation.validate(safe, 1024));
        assertThrows(IllegalArgumentException.class, () -> validation.validate(unsafe, 1024));
    }
}
