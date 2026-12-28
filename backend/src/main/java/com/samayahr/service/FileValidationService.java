package com.samayahr.service;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileValidationService {
    private static final Map<String, String> TYPES = Map.of(
            "pdf", "application/pdf",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "gif", "image/gif",
            "svg", "image/svg+xml");

    public ValidatedFile validate(MultipartFile file, long maxBytes) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a non-empty file.");
        if (file.getSize() > maxBytes) throw new IllegalArgumentException("File exceeds the allowed size.");
        String name = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
        name = name.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\r\\n\\\"\\x00]", "_").trim();
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) throw new IllegalArgumentException("File extension is required.");
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        String expectedType = TYPES.get(extension);
        if (expectedType == null) throw new IllegalArgumentException("Only PDF, JPEG, PNG, and GIF files are supported.");

        String suppliedType = file.getContentType();
        if (suppliedType != null && !expectedType.equalsIgnoreCase(suppliedType)
                && !("image/jpeg".equals(expectedType) && "image/jpg".equalsIgnoreCase(suppliedType))) {
            throw new IllegalArgumentException("File content type does not match its extension.");
        }
        byte[] header = file.getBytes();
        if (!matchesSignature(extension, header)) throw new IllegalArgumentException("File content is invalid or corrupted.");
        return new ValidatedFile(name, extension, expectedType,
                "pdf".equals(extension) ? "raw" : "image");
    }

    private boolean matchesSignature(String extension, byte[] bytes) {
        if ("pdf".equals(extension)) return startsWith(bytes, "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        if ("png".equals(extension)) return startsWith(bytes, new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a});
        if ("jpg".equals(extension) || "jpeg".equals(extension)) return bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff;
        if ("svg".equals(extension)) {
            String svg = new String(bytes, java.nio.charset.StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
            return svg.contains("<svg") && !svg.contains("<script") && !svg.contains("<foreignobject")
                    && !svg.contains("<!doctype") && !svg.contains("<!entity")
                    && !svg.matches("(?s).*\\son[a-z0-9_-]+\\s*=.*")
                    && !svg.matches("(?s).*(?:href|xlink:href)\\s*=\\s*[\\\"']\\s*(?:https?:|//|javascript:).*" )
                    && !svg.matches("(?s).*url\\(\\s*[\\\"']?\\s*(?:https?:|//).*" );
        }
        return bytes.length >= 6 && (new String(bytes, 0, 6, java.nio.charset.StandardCharsets.US_ASCII).equals("GIF87a")
                || new String(bytes, 0, 6, java.nio.charset.StandardCharsets.US_ASCII).equals("GIF89a"));
    }

    private boolean startsWith(byte[] bytes, byte[] signature) {
        if (bytes.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) if (bytes[i] != signature[i]) return false;
        return true;
    }

    public record ValidatedFile(String safeName, String extension, String mimeType, String resourceType) {}
}
