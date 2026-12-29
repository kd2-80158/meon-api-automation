package com.api.models.response.ocr;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.testng.Assert;
import org.testng.SkipException;
import com.api.pages.MaskAadhaarOCRPage;
import io.restassured.response.Response;

public class MaskAadhaarOCRResponse {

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

	public static MaskAadhaarOCRResponse parse(Response response, File file, com.google.gson.Gson gson) {
		String payload = response == null ? "" : response.asString();
		try {
			if (payload == null || payload.trim().isEmpty())
				throw new AssertionError("Empty OCR response for " + file.getName());
			String trimmed = payload.trim();
			if (!trimmed.startsWith("{"))
				throw new AssertionError("OCR endpoint returned non-JSON content for " + file.getName()
						+ " (HTTP " + response.statusCode() + "): " + trimmed.substring(0, Math.min(200, trimmed.length())));
			MaskAadhaarOCRResponse parsed = gson.fromJson(trimmed, MaskAadhaarOCRResponse.class);
			Assert.assertNotNull(parsed, "Empty OCR response for " + file.getName()); return parsed;
		} catch (AssertionError ex) { throw ex;
		} catch (RuntimeException ex) { throw new AssertionError("Invalid OCR JSON for " + file.getName() + " (HTTP " + response.statusCode() + ")", ex); }
	}

	public static MaskAadhaarOCRResponse successfulResponse(MaskAadhaarOCRPage page, File file, com.google.gson.Gson gson) {
		Response response = page.mask(file, true);
		Assert.assertEquals(response.statusCode(), 200, "Upload failed for " + file.getName());
		MaskAadhaarOCRResponse result = parse(response, file, gson);
		Assert.assertTrue(result.isSuccess(), "Masking failed for " + file.getName() + ": " + result.getMsg());
		Assert.assertTrue(result.getMasked_image_base64() != null && !result.getMasked_image_base64().trim().isEmpty(), "Missing processed document");
		return result;
	}

	public static void assertRejected(MaskAadhaarOCRPage page, File file, com.google.gson.Gson gson) {
		Response response = page.mask(file, true);
		Assert.assertTrue(response.statusCode() >= 200 && response.statusCode() < 500, "Unexpected server error: HTTP " + response.statusCode());
		MaskAadhaarOCRResponse result = parse(response, file, gson);
		Assert.assertFalse(result.isSuccess(), "Document was unexpectedly accepted");
		Assert.assertTrue(result.getMasked_image_base64() == null || result.getMasked_image_base64().trim().isEmpty(), "Rejected document returned processed content");
	}
	public static void verifyMaskedFixture(MaskAadhaarOCRPage page, File file, com.google.gson.Gson gson) {
		MaskAadhaarOCRResponse result = successfulResponse(page, file, gson);
		Assert.assertTrue(result.getMasked_image_base64() != null && !result.getMasked_image_base64().trim().isEmpty(), "Missing masked output");
	}

	public static String extractPdfText(File pdf) throws IOException, InterruptedException {
		final Process process;
		try { process = new ProcessBuilder("pdftotext", "-layout", pdf.getAbsolutePath(), "-").redirectErrorStream(true).start(); }
		catch (IOException ex) { throw new SkipException("pdftotext is required for the copyable PDF test", ex); }
		byte[] output = process.getInputStream().readAllBytes();
		Assert.assertEquals(process.waitFor(), 0, "Could not extract text from " + pdf.getName());
		return new String(output, StandardCharsets.UTF_8);
	}

	private String masked_image_base64;
	private boolean success;
	private String msg;
	private String error;

	public MaskAadhaarOCRResponse() {
	}

	public String getMasked_image_base64() {
		return masked_image_base64;
	}

	public void setMasked_image_base64(String masked_image_base64) {
		this.masked_image_base64 = masked_image_base64;
	}

	public boolean isSuccess() {
		return success;
	}

	public void setSuccess(boolean success) {
		this.success = success;
	}

	public String getMsg() {
		return msg;
	}

	public void setMsg(String msg) {
		this.msg = msg;
	}

	public String getError() {
		return error;
	}

	public void setError(String error) {
		this.error = error;
	}

}
