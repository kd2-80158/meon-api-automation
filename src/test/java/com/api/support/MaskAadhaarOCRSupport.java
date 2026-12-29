package com.api.support;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.testng.SkipException;
import com.api.models.response.ocr.MaskAadhaarOCRResponse;
import com.api.pages.MaskAadhaarOCRPage;
import com.google.gson.Gson;
import io.restassured.response.Response;

/** Shared fixture, transport and contract helpers for Mask Aadhaar tests. */
public final class MaskAadhaarOCRSupport {
    private MaskAadhaarOCRSupport() { }
    public static File requiredFixture(String key, String defaultRelativePath) {
        String override = System.getProperty("masking.fixture." + key);
        if ((override == null || override.trim().isEmpty()) && defaultRelativePath == null)
            throw new SkipException("Set -Dmasking.fixture." + key + "=<filename in testdata/maskaadhaar>");
        File file = override == null || override.trim().isEmpty()
                ? new File(System.getProperty("user.dir"), "src/test/resources/testdata/" + defaultRelativePath)
                : new File(new File(System.getProperty("user.dir"), "src/test/resources/testdata/maskaadhaar"), override);
        if (!file.isFile() || file.length() == 0) throw new SkipException("Missing nonempty fixture: " + file.getAbsolutePath());
        return file;
    }
    public static Response mask(MaskAadhaarOCRPage page, File file) { return page.mask(file, true); }
    public static MaskAadhaarOCRResponse parse(Response response, File file, Gson gson) {
        try {
            MaskAadhaarOCRResponse parsed = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);
            if (parsed == null) throw new AssertionError("Empty OCR response for " + file.getName());
            return parsed;
        } catch (RuntimeException ex) {
            throw new AssertionError("Invalid OCR JSON for " + file.getName() + " (HTTP " + response.statusCode() + ")", ex);
        }
    }
    public static String extractPdfText(File pdf) throws IOException, InterruptedException {
        final Process process;
        try { process = new ProcessBuilder("pdftotext", "-layout", pdf.getAbsolutePath(), "-").redirectErrorStream(true).start(); }
        catch (IOException ex) { throw new SkipException("pdftotext is required for the copyable PDF test", ex); }
        byte[] output = process.getInputStream().readAllBytes();
        int exitCode = process.waitFor();
        if (exitCode != 0) throw new AssertionError("Could not extract text from " + pdf.getName());
        return new String(output, StandardCharsets.UTF_8);
    }
}
