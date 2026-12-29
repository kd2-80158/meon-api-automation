package com.api.pages;

import java.io.File;
import com.api.base.AuthService;
import com.api.utility.JSONUtility;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.SkipException;
import com.api.models.response.ocr.MaskAadhaarOCRResponse;
import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Transport layer for the Aadhaar masking endpoint. */
public class MaskAadhaarOCRPage {
    private final String baseUri = JSONUtility.getOcr().getUrl();
    private final Gson gson = new Gson();

    public Response mask(File file, boolean debug) {
        return RestAssured.given().relaxedHTTPSValidation().baseUri(baseUri)
                .contentType(ContentType.MULTIPART).multiPart("file", file)
                .multiPart("debug", debug).post(AuthService.BASE_PATH_OCR_MASK_AADHAAR);
    }

    public File requiredFixture(String key, String defaultRelativePath) {
        String override = System.getProperty("masking.fixture." + key);
        if ((override == null || override.trim().isEmpty()) && defaultRelativePath == null)
            throw new SkipException("Set -Dmasking.fixture." + key + "=<filename in testdata/maskaadhaar>");
        File file = override == null || override.trim().isEmpty()
                ? new File(System.getProperty("user.dir"), "src/test/resources/testdata/" + defaultRelativePath)
                : new File(new File(System.getProperty("user.dir"), "src/test/resources/testdata/maskaadhaar"), override);
        if (!file.isFile() || file.length() == 0) throw new SkipException("Missing nonempty fixture: " + file.getAbsolutePath());
        return file;
    }

    public MaskAadhaarOCRResponse successfulResponse(File file) {
        Response response = mask(file, true);
        Assert.assertEquals(response.statusCode(), 200, "Upload failed for " + file.getName());
        MaskAadhaarOCRResponse result = parseOcrResponse(response, file);
        Assert.assertTrue(result.isSuccess(), "Masking failed for " + file.getName() + ": " + result.getMsg());
        Assert.assertTrue(result.getMasked_image_base64() != null && !result.getMasked_image_base64().trim().isEmpty(), "Missing processed document");
        return result;
    }

    public void verifyMaskedFixture(File file) {
        MaskAadhaarOCRResponse result = successfulResponse(file);
        Assert.assertTrue(result.getMasked_image_base64() != null && !result.getMasked_image_base64().trim().isEmpty(), "Missing masked output");
    }

    public void assertRejectedFixture(File file) {
        Response response = mask(file, true);
        Assert.assertTrue(response.statusCode() >= 200 && response.statusCode() < 500, "Unexpected server error: HTTP " + response.statusCode());
        MaskAadhaarOCRResponse result = parseOcrResponse(response, file);
        Assert.assertFalse(result.isSuccess(), "Document was unexpectedly accepted");
        Assert.assertTrue(result.getMasked_image_base64() == null || result.getMasked_image_base64().trim().isEmpty(), "Rejected document returned processed content");
    }

    public String extractPdfText(File pdf) throws IOException, InterruptedException {
        final Process process;
        try { process = new ProcessBuilder("pdftotext", "-layout", pdf.getAbsolutePath(), "-").redirectErrorStream(true).start(); }
        catch (IOException ex) { throw new SkipException("pdftotext is required for the copyable PDF test", ex); }
        byte[] output = process.getInputStream().readAllBytes();
        Assert.assertEquals(process.waitFor(), 0, "Could not extract text from " + pdf.getName());
        return new String(output, StandardCharsets.UTF_8);
    }

    public MaskAadhaarOCRResponse parseOcrResponse(Response response, File file) {
        try {
            MaskAadhaarOCRResponse parsed = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);
            Assert.assertNotNull(parsed, "Empty OCR response for " + file.getName());
            return parsed;
        } catch (RuntimeException ex) {
            throw new AssertionError("Invalid OCR JSON for " + file.getName() + " (HTTP " + response.statusCode() + ")", ex);
        }
    }
}
