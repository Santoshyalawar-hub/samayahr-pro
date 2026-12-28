package com.samayahr.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import net.sourceforge.tess4j.Tesseract;

/** Extracts a small set of reviewable employee fields without retaining source files or raw OCR text. */
@Service
public class EmployeeDocumentOcrService {
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final int MAX_PDF_PAGES = 8;
    private static final float MAX_PAGE_POINTS = 14f * 72f;
    private static final Set<String> TYPES = Set.of("AADHAAR", "PAN", "RESUME", "EDUCATION",
            "OFFER_LETTER", "JOINING_LETTER", "BANK_STATEMENT", "BANK_PASSBOOK", "CANCELLED_CHEQUE");

    @Value("${app.ocr.tesseract.datapath:}")
    private String dataPath;

    @Value("${app.ocr.tesseract.language:eng}")
    private String language;

    public Map<String, String> extract(MultipartFile upload, String documentType) throws IOException {
        if (upload == null || upload.isEmpty()) {
            throw new IllegalArgumentException("Choose a document to scan.");
        }
        if (upload.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("The OCR document must be 10 MB or smaller.");
        }
        String type = documentType == null ? "" : documentType.trim().toUpperCase(Locale.ROOT);
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException("Choose Aadhaar, PAN, resume, or education document.");
        }
        String originalName = upload.getOriginalFilename() == null ? "" : upload.getOriginalFilename();
        String extension = originalName.contains(".")
                ? originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!Set.of("jpg", "jpeg", "png", "pdf").contains(extension)) {
            throw new IllegalArgumentException("Supported formats are JPG, JPEG, PNG, and PDF.");
        }

        Path temporary = Files.createTempFile("samayahr-employee-ocr-", "." + extension);
        try {
            upload.transferTo(temporary);
            String ocrLanguage = language == null || language.isBlank() ? "eng" : language.trim();
            Tesseract tesseract = new Tesseract();
            tesseract.setDatapath(resolveTessdataPath(ocrLanguage));
            tesseract.setLanguage(ocrLanguage);

            StringBuilder recognized = new StringBuilder();
            if ("pdf".equals(extension)) {
                try (PDDocument pdf = Loader.loadPDF(temporary.toFile())) {
                    if (pdf.getNumberOfPages() == 0) throw new IllegalArgumentException("The PDF has no pages.");
                    if (pdf.getNumberOfPages() > MAX_PDF_PAGES) {
                        throw new IllegalArgumentException("For OCR, the PDF must have 8 pages or fewer.");
                    }
                    PDFRenderer renderer = new PDFRenderer(pdf);
                    for (int i = 0; i < pdf.getNumberOfPages(); i++) {
                        var pageSize = pdf.getPage(i).getMediaBox();
                        if (pageSize.getWidth() > MAX_PAGE_POINTS || pageSize.getHeight() > MAX_PAGE_POINTS) {
                            throw new IllegalArgumentException("A PDF page is too large to scan safely.");
                        }
                        append(recognized, tesseract.doOCR(renderer.renderImageWithDPI(i, 250)));
                    }
                }
            } else {
                BufferedImage image = ImageIO.read(temporary.toFile());
                if (image == null) throw new IllegalArgumentException("The image could not be read.");
                append(recognized, tesseract.doOCR(image));
            }

            Map<String, String> fields = parse(recognized.toString(), type);
            if (fields.isEmpty()) {
                throw new IllegalArgumentException("No supported employee details were readable. Try a clearer image or enter the details manually.");
            }
            if ("PAN".equals(type) && !fields.containsKey("panNumber")) {
                throw new IllegalArgumentException("No PAN number was found. Check the document type or upload a clearer PAN card.");
            }
            if ("AADHAAR".equals(type) && !fields.containsKey("documentNumber")) {
                throw new IllegalArgumentException("No Aadhaar number was found. Check the document type or upload a clearer Aadhaar card.");
            }
            if (Set.of("BANK_STATEMENT", "BANK_PASSBOOK", "CANCELLED_CHEQUE").contains(type)
                    && fields.keySet().stream().noneMatch(Set.of("accountNumber", "ifscCode", "bankName", "accountHolderName")::contains)) {
                throw new IllegalArgumentException("No bank details were found. Check the document type or upload a clearer bank document.");
            }
            return fields;
        } catch (net.sourceforge.tess4j.TesseractException e) {
            throw new IllegalStateException("OCR could not read this file. Check that Tesseract and its language data are installed.", e);
        } catch (LinkageError e) {
            throw new IllegalStateException("The OCR engine is unavailable. Install Tesseract and its language data, then restart the service.", e);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private String resolveTessdataPath(String ocrLanguage) {
        java.util.List<Path> candidates = new java.util.ArrayList<>();
        if (dataPath != null && !dataPath.isBlank()) {
            Path configured = Path.of(dataPath.trim());
            candidates.add(configured);
            candidates.add(configured.resolve("tessdata"));
        }

        String programFiles = System.getenv("ProgramFiles");
        if (programFiles != null && !programFiles.isBlank()) {
            candidates.add(Path.of(programFiles, "Tesseract-OCR", "tessdata"));
        }
        candidates.add(Path.of("C:/Program Files/Tesseract-OCR/tessdata"));
        candidates.add(Path.of("C:/Program Files (x86)/Tesseract-OCR/tessdata"));
        candidates.add(Path.of("/usr/share/tesseract-ocr/5/tessdata"));
        candidates.add(Path.of("/usr/share/tesseract-ocr/4.00/tessdata"));
        candidates.add(Path.of("/usr/share/tessdata"));
        candidates.add(Path.of("./tessdata"));

        for (Path candidate : candidates) {
            boolean hasAllLanguages = java.util.Arrays.stream(ocrLanguage.split("\\+"))
                    .map(String::trim)
                    .filter(part -> !part.isEmpty())
                    .allMatch(part -> Files.isRegularFile(candidate.resolve(part + ".traineddata")));
            if (hasAllLanguages) return candidate.toAbsolutePath().normalize().toString();
        }

        throw new IllegalStateException("Tesseract language data for '" + ocrLanguage
                + "' was not found. Set TESSDATA_PREFIX to the folder containing the required .traineddata files.");
    }

    private static void append(StringBuilder target, String text) {
        if (text != null && !text.isBlank()) target.append(text).append('\n');
    }

    private static Map<String, String> parse(String text, String type) {
        Map<String, String> fields = new LinkedHashMap<>();
        boolean personalDocument = Set.of("AADHAAR", "PAN", "RESUME", "EDUCATION", "OFFER_LETTER", "JOINING_LETTER").contains(type);
        boolean contactDocument = Set.of("RESUME", "OFFER_LETTER", "JOINING_LETTER").contains(type);
        if (contactDocument) {
            put(fields, "email", first(text, "(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b"));
            put(fields, "mobile", first(text, "(?<!\\d)(?:\\+?91[\\s-]?)?[6-9]\\d{9}(?!\\d)"));
        }

        String name = personalDocument ? labeled(text, "(?:full\\s+name|name)") : "";
        if (name.isEmpty() && "RESUME".equals(type)) {
            for (String line : text.split("\\R")) {
                String candidate = line.trim().replaceAll("\\s{2,}", " ");
                if (candidate.matches("[A-Za-z][A-Za-z .'-]{2,59}")
                        && !candidate.matches("(?i).*(resume|curriculum vitae|profile|contact|professional summary|summary|experience|education|skills|objective).*")) {
                    name = candidate;
                    break;
                }
            }
        }
        put(fields, "fullName", cleanName(name));

        if (Set.of("AADHAAR", "PAN", "RESUME").contains(type)) {
            String date = first(text, "(?i)(?:date\\s+of\\s+birth|dob|birth\\s+date)\\s*[:\\-]?\\s*(\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{2,4}|\\d{4}[/.-]\\d{1,2}[/.-]\\d{1,2})");
            if (!date.isEmpty()) put(fields, "dob", normalizeDate(date));
        }
        if (Set.of("OFFER_LETTER", "JOINING_LETTER").contains(type)) {
            String joiningDate = first(text, "(?i)(?:date\\s+of\\s+joining|joining\\s+date|start\\s+date|date\\s+of\\s+commencement)\\s*[:\\-]?\\s*(\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{2,4}|\\d{4}[/.-]\\d{1,2}[/.-]\\d{1,2})");
            if (!joiningDate.isEmpty()) put(fields, "joiningDate", normalizeDate(joiningDate));
            put(fields, "employeeId", labeledLine(text, "employee\\s*(?:id|number|no\\.?)"));
            put(fields, "department", labeledLine(text, "department|business\\s+unit|team"));
            put(fields, "position", labeledLine(text, "designation|job\\s+title|position|role"));
            put(fields, "annualCtc", money(text, "annual\\s+(?:ctc|salary|compensation)|ctc\\s+per\\s+annum|total\\s+annual\\s+compensation"));
            put(fields, "monthlyGross", money(text, "monthly\\s+(?:gross|salary|ctc|compensation)"));
        }
        if (Set.of("BANK_STATEMENT", "BANK_PASSBOOK", "CANCELLED_CHEQUE").contains(type)) {
            put(fields, "bankName", labeledLine(text, "bank\\s+name|name\\s+of\\s+bank"));
            put(fields, "accountHolderName", labeledLine(text, "account\\s+holder(?:\\s+name)?|name\\s+of\\s+account\\s+holder|customer\\s+name"));
            String account = first(text, "(?i)(?:account\\s*(?:number|no\\.?|#)|a\\/c\\s*(?:number|no\\.?|#))\\s*[:\\-]?\\s*([0-9][0-9\\s-]{7,22})");
            String digits = account.replaceAll("\\D", "");
            if (digits.length() >= 8 && digits.length() <= 18) put(fields, "accountNumber", digits);
            put(fields, "ifscCode", first(text, "(?i)\\b([A-Z]{4}0[A-Z0-9]{6})\\b").toUpperCase(Locale.ROOT));
            put(fields, "branchName", labeledLine(text, "branch(?:\\s+name)?"));
            put(fields, "accountType", first(text, "(?i)\\b(SAVINGS|CURRENT|SALARY)\\s+(?:ACCOUNT|A\\/C)\\b").toUpperCase(Locale.ROOT));
            put(fields, "micrCode", first(text, "(?i)\\bMICR\\s*(?:CODE)?\\s*[:\\-]?\\s*(\\d{9})"));
            put(fields, "swiftCode", first(text, "(?i)\\bSWIFT\\s*(?:CODE|BIC)?\\s*[:\\-]?\\s*([A-Z0-9]{8}(?:[A-Z0-9]{3})?)").toUpperCase(Locale.ROOT));
        }
        if ("AADHAAR".equals(type)) {
            String gender = first(text, "(?i)\\b(female|male|transgender)\\b");
            if (!gender.isEmpty()) put(fields, "gender", Character.toUpperCase(gender.charAt(0)) + gender.substring(1).toLowerCase(Locale.ROOT));
        }
        if ("PAN".equals(type)) {
            String pan = first(text, "(?i)\\b[A-Z]{5}[0-9]{4}[A-Z]\\b");
            if (!pan.isEmpty()) put(fields, "panNumber", pan.toUpperCase(Locale.ROOT));
        }
        if ("AADHAAR".equals(type)) {
            String aadhaar = first(text, "(?<!\\d)(\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4})(?!\\d)");
            if (!aadhaar.isEmpty()) put(fields, "documentNumber", aadhaar.replaceAll("[\\s-]", ""));
        }
        return fields;
    }

    private static String labeled(String text, String label) {
        return first(text, "(?im)^\\s*" + label + "\\s*[:\\-]?\\s*([A-Za-z][A-Za-z .'-]{2,79})\\s*$");
    }

    private static String labeledLine(String text, String label) {
        return first(text, "(?im)^\\s*(?:" + label + ")\\s*[:\\-]?\\s*([^\\r\\n]{2,100})");
    }

    private static String money(String text, String label) {
        String value = first(text, "(?i)(?:" + label + ")\\s*[:\\-]?\\s*(?:INR|₹|Rs\\.?\\s*)?\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)");
        return value.replace(",", "");
    }

    private static String first(String text, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text == null ? "" : text);
        return matcher.find() ? matcher.group(matcher.groupCount() > 0 ? 1 : 0).trim() : "";
    }

    private static String cleanName(String value) {
        return value == null ? "" : value.replaceAll("\\s{2,}", " ").trim();
    }

    private static String normalizeDate(String value) {
        String candidate = value.replace('.', '/').replace('-', '/');
        for (DateTimeFormatter formatter : new DateTimeFormatter[] {
                DateTimeFormatter.ofPattern("d/M/uuuu"),
                new DateTimeFormatterBuilder().appendPattern("d/M/")
                        .appendValueReduced(ChronoField.YEAR, 2, 2, 1950).toFormatter(),
                DateTimeFormatter.ofPattern("uuuu/M/d") }) {
            try { return LocalDate.parse(candidate, formatter).toString(); }
            catch (DateTimeParseException ignored) { }
        }
        return "";
    }

    private static void put(Map<String, String> fields, String key, String value) {
        if (value != null && !value.isBlank()) fields.put(key, value.trim());
    }
}
