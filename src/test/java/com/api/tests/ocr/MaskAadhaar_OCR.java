package com.api.tests.ocr;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Map;

import org.apache.logging.log4j.Logger;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import com.api.base.AuthService;
import com.api.base.BaseTest;
import com.api.dataprovider.OCRFileDataProvider;
import com.api.models.response.ocr.MaskAadhaarOCRResponse;
import com.api.pages.MaskAadhaarOCRPage;
import com.api.support.MaskAadhaarOCRSupport;
import com.api.utility.JSONUtility;
import com.api.utility.LoggerUtility;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

@Listeners({ com.api.listeners.TestListener.class })
public class MaskAadhaar_OCR extends BaseTest {

	Logger logger;
	AuthService authService;
	Response response;
	RequestSpecification rs;
	Gson gson;
	MaskAadhaarOCRPage maskPage;

	String baseURI = JSONUtility.getOcr().getUrl();
	private static final String TEST_DATA = "src/test/resources/testdata/";

	private static final String MASKING_API_URL = System.getProperty("masking.api.url",
			"https://masking.meon.co.in/v1/masking/detect");

	@BeforeMethod
	public void setup() {
		authService = new AuthService("ocr");
		logger = LoggerUtility.getLogger(this.getClass());
		rs = RestAssured.given().relaxedHTTPSValidation();
		gson = new Gson();
		maskPage = new MaskAadhaarOCRPage();
	}

	@Test(description = "tc_maskaadhaar_01 - Verify Aadhaar masking with valid Aadhaar image", priority = 1, alwaysRun = true, groups = {
			"e2e", "smoke",
			"regression" }, dataProvider = "aadhaarMaskedFiles", dataProviderClass = OCRFileDataProvider.class)
	public void verifyResponseWithValidAadhaarImage_MaskAadhaarOCR(File imageFile) {

		if (imageFile == null || !imageFile.exists() || imageFile.length() == 0) {
			throw new RuntimeException("Failed to find Aadhaar file: " + imageFile);
		}

		logger.info("===== Running OCR test for file: {} =====", imageFile.getName());

		response = mask(imageFile);

		logger.info("OCR response status for {}: {}", imageFile.getName(), response.statusCode());

		MaskAadhaarOCRResponse ocrResponse = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);

		softAssert.assertTrue(ocrResponse.isSuccess(), "OCR API failed for " + imageFile.getName());

		if (ocrResponse.isSuccess()) {
			assertMaskedOutput(imageFile, ocrResponse);
		}

		softAssert.assertAll();
	}

	@Test(description = "tc_maskaadhaar_08 - Verify upload of image without Aadhaar number", priority = 8, groups = {
			"e2e", "sanity" })
	public void verifyResponseWithNonAadhaarImage_MaskAadhaarOCR() {

		File file = new File(System.getProperty("user.dir") + "/src/test/resources/testdata/PANcardSaurabh.jpeg");

		if (!file.exists() || file.length() == 0) {
			throw new RuntimeException("Failed to locate file: " + file.getName());
		}

		logger.info("===== Running OCR test for file: {} =====", file.getName());

		response = mask(file);

		MaskAadhaarOCRResponse ocrResponse = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);

		softAssert.assertFalse(ocrResponse.isSuccess());
		softAssert.assertEquals(ocrResponse.getMsg(),
				"Unable to detect Aadhaar card. Please upload a clear Aadhaar card");
		softAssert.assertAll();
	}

	@Test(description = "tc_maskaadhaar_10 - Verify request with empty file", priority = 10, groups = { "e2e",
			"sanity" })
	public void verifyResponseWithEmptyFile_MaskAadhaarOCR() {

		File file = new File(System.getProperty("user.dir") + "/src/test/resources/testdata/aadhaar/emptyfile.png");

		if (!file.exists()) {
			throw new RuntimeException("Failed to locate file: " + file.getName());
		}

		logger.info("===== Running OCR test for file: {} =====", file.getName());

		response = mask(file);

		MaskAadhaarOCRResponse ocrResponse = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);

		softAssert.assertFalse(ocrResponse.isSuccess());
		softAssert.assertEquals(ocrResponse.getMsg(),
				"Unable to detect Aadhaar card. Please upload a clear Aadhaar document.");
		softAssert.assertAll();
	}

	@Test(description = "tc_maskaadhaar_11 - Verify upload of unsupported file format", priority = 11, groups = { "e2e",
			"sanity" })
	public void verifyResponseWithUnsupportedFileFormat_MaskAadhaarOCR() {

		File file = new File(System.getProperty("user.dir") + "/src/test/resources/testdata/aadhaar/aadhaar.txt");

		if (!file.exists() || file.length() == 0) {
			throw new RuntimeException("Failed to locate file: " + file.getName());
		}

		logger.info("===== Running OCR test for file: {} =====", file.getName());

		response = mask(file);

		MaskAadhaarOCRResponse ocrResponse = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);

		softAssert.assertFalse(ocrResponse.isSuccess());
		softAssert.assertEquals(ocrResponse.getError(),
				"Unsupported file type. Allowed extensions: bmp, jpeg, jpg, pdf, png, tif, tiff, webp");
		softAssert.assertAll();
	}

	@Test(description = "tc_maskaadhaar_12 - Verify upload of PDF instead of image", priority = 12, groups = { "e2e",
			"sanity" })
	public void verifyResponseWithPDFFileFormat_MaskAadhaarOCR() {

		File file = new File(
				System.getProperty("user.dir") + "/src/test/resources/testdata/aadhaar/aadhaarmask_neeraj.pdf");

		if (!file.exists() || file.length() == 0) {
			throw new RuntimeException("Failed to locate file: " + file.getName());
		}

		logger.info("===== Running OCR test for file: {} =====", file.getName());

		response = mask(file);

		MaskAadhaarOCRResponse ocrResponse = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);

		softAssert.assertTrue(ocrResponse.isSuccess(), "OCR API failed for " + file.getName());

		if (ocrResponse.isSuccess()) {
			assertMaskedOutput(file, ocrResponse);
		}

		softAssert.assertAll();
	}

	private void assertMaskedOutput(File sourceFile, MaskAadhaarOCRResponse ocrResponse) {

		String maskedImageBase64 = ocrResponse.getMasked_image_base64();

		softAssert.assertTrue(maskedImageBase64 != null && !maskedImageBase64.trim().isEmpty(),
				"OCR returned no masked_image_base64 for " + sourceFile.getName());

		if (maskedImageBase64 == null || maskedImageBase64.trim().isEmpty()) {
			return;
		}

		Response maskingResponse = RestAssured
				.given().contentType(ContentType.JSON).body(gson.toJson(Map.of("document_type", "aadhaar", "file_name",
						sourceFile.getName(), "debug", true, "file_base64", maskedImageBase64)))
				.when().post(MASKING_API_URL);

		logger.info("Masking check for {}: HTTP {}", sourceFile.getName(), maskingResponse.statusCode());

		softAssert.assertEquals(maskingResponse.statusCode(), 200,
				"Masking API failed for " + sourceFile.getName() + ": " + maskingResponse.asString());

		if (maskingResponse.statusCode() != 200) {
			return;
		}

		JsonObject body = JsonParser.parseString(maskingResponse.asString()).getAsJsonObject();

		boolean success = body.has("success") && body.get("success").getAsBoolean();

		softAssert.assertTrue(success, "Masking API returned success=false for " + sourceFile.getName());

		if (!success || !body.has("result") || body.get("result").isJsonNull()) {
			return;
		}

		JsonObject result = body.getAsJsonObject("result");

		if (!result.has("document_type") || result.get("document_type").isJsonNull()) {
			softAssert.fail("Masking API omitted document_type for " + sourceFile.getName());
			return;
		}

		String status = result.has("masking_status") && !result.get("masking_status").isJsonNull()
				? result.get("masking_status").getAsString()
				: null;

		logger.info("Masking check for {}: status={}, pages={}", sourceFile.getName(), status,
				result.has("detected_page_numbers") ? result.get("detected_page_numbers") : "missing");

		softAssert.assertEquals(result.get("document_type").getAsString(), "aadhaar",
				"Unexpected document_type for " + sourceFile.getName());

		softAssert.assertEquals(status, "masked", "OCR output is exposed or its masking could not be confirmed for "
				+ sourceFile.getName() + ". Masking API result: " + maskingResponse.asString());
	}

	
	@Test(description = "tc_maskaadhaar_35 - Copyable PDF must not expose the original Aadhaar number", priority = 35, groups = "regression")
	public void verifyCopyablePdfDoesNotExposeAadhaar() {
		checkCopyablePdfDoesNotExposeAadhaar();
	}

	private void checkCopyablePdfDoesNotExposeAadhaar() {
		File file = MaskAadhaarOCRResponse.requiredFixture("copyablePdf", "pdfmaskedaadhaar/valid/AnmolSharmaDigital.pdf");
		String originalText;
		try {
			originalText = MaskAadhaarOCRResponse.extractPdfText(file);
		} catch (IOException | InterruptedException ex) {
			throw new AssertionError("Could not inspect the selectable text in " + file.getName(), ex);
		}
		Set<String> originalNumbers = new HashSet<>();
		Matcher matcher = Pattern.compile("(?<!\\d)(?:\\d[ -]?){11}\\d(?!\\d)").matcher(originalText);
		while (matcher.find()) {
			originalNumbers.add(matcher.group().replaceAll("\\D", ""));
		}
		Assert.assertFalse(originalNumbers.isEmpty(), "Input PDF has no selectable 12 digit number");

		MaskAadhaarOCRResponse result = MaskAadhaarOCRResponse.successfulResponse(maskPage, file, gson);
		File output;
		try {
			output = File.createTempFile("masked-aadhaar-", ".pdf");
		} catch (IOException ex) {
			throw new AssertionError("Could not create temporary PDF for masking verification", ex);
		}
		try {
			Files.write(output.toPath(), Base64.getDecoder().decode(result.getMasked_image_base64()));
			String processedText = MaskAadhaarOCRResponse.extractPdfText(output).replaceAll("\\D", "");
			for (String number : originalNumbers) {
				Assert.assertFalse(processedText.contains(number),
						"Original 12 digit number is still copyable from the output PDF");
			}
			assertMaskedOutput(file, result);
			softAssert.assertAll();
		} catch (IOException | InterruptedException ex) {
			throw new AssertionError("Could not inspect processed PDF for " + file.getName(), ex);
		} finally {
			try {
				Files.deleteIfExists(output.toPath());
			} catch (IOException ex) {
				output.deleteOnExit();
			}
		}
	}

	@Test(description = "tc_maskaadhaar_14 - Verify upload of blurred Aadhaar image", priority = 14, groups = "regression")
	public void verifyPoorQualityAadhaar() {
		MaskAadhaarOCRResponse.verifyMaskedFixture(maskPage, MaskAadhaarOCRResponse.requiredFixture("poorQuality", "aadhaar/blurredimageaadhaar.png"), gson);
	}

	@Test(description = "tc_maskaadhaar_17 - Verify upload of rotated Aadhaar image (90 degrees)", priority = 17, groups = "regression")
	public void verifyRotatedAadhaar() {
		MaskAadhaarOCRResponse.verifyMaskedFixture(maskPage, MaskAadhaarOCRResponse.requiredFixture("rotated", "aadhaar/90degreeaadhaarimage.jpeg"), gson);
	}

	@Test(description = "tc_maskaadhaar_03 - Verify masking for Aadhaar image in JPG format", priority = 3, groups = "regression")
	public void verifyJpegAndPngAadhaar() {
		MaskAadhaarOCRResponse.verifyMaskedFixture(maskPage, MaskAadhaarOCRResponse.requiredFixture("jpeg", "maskaadhaar/743320961368.jpg"), gson);
	}

	@Test(description = "tc_maskaadhaar_04 - Verify masking for Aadhaar image in JPEG format", priority = 4, groups = "regression")
	public void verifyJpegAadhaar() {
		MaskAadhaarOCRResponse.verifyMaskedFixture(maskPage, MaskAadhaarOCRResponse.requiredFixture("jpeg", "maskaadhaar/743320961368.jpg"), gson);
	}

	@Test(description = "tc_maskaadhaar_05 - Verify masking for Aadhaar image in PNG format", priority = 5, groups = "regression")
	public void verifyPngAadhaar() {
		MaskAadhaarOCRResponse.verifyMaskedFixture(maskPage, MaskAadhaarOCRResponse.requiredFixture("png", "maskaadhaar/743320961368.png"), gson);
	}

	@Test(description = "tc_maskaadhaar_16 - Verify upload of partially visible Aadhaar card", priority = 16, groups = "regression")
	public void verifyPartiallyMaskedAadhaar() {
		MaskAadhaarOCRResponse.assertRejected(maskPage, MaskAadhaarOCRResponse.requiredFixture("partial", null), gson);
	}

	@Test(description = "tc_maskaadhaar_24 - Stored document matches processed Aadhaar", priority = 24, groups = "regression")
	public void verifyProcessedAadhaarReplacedOriginal() throws Exception {
		String storedUrl = System.getProperty("masking.stored.url");
		if (storedUrl == null || storedUrl.trim().isEmpty()) {
			throw new SkipException("Set -Dmasking.stored.url=<document retrieval URL>");
		}
		File original = MaskAadhaarOCRResponse.requiredFixture("replacement", "maskaadhaar/6.jpeg");
		MaskAadhaarOCRResponse result = MaskAadhaarOCRResponse.successfulResponse(maskPage, original, gson);
		byte[] processed = Base64.getDecoder().decode(result.getMasked_image_base64());
		Assert.assertFalse(Arrays.equals(Files.readAllBytes(original.toPath()), processed),
				"Processed document is identical to the original");

		RequestSpecification request = RestAssured.given().relaxedHTTPSValidation();
		String token = System.getProperty("masking.stored.token");
		if (token != null && !token.trim().isEmpty()) {
			request.header("Authorization", "Bearer " + token);
		}
		Response storedResponse = request.get(storedUrl);
		Assert.assertEquals(storedResponse.statusCode(), 200, "Could not retrieve stored document");
		String base64Path = System.getProperty("masking.stored.base64.path");
		byte[] stored = base64Path == null || base64Path.trim().isEmpty() ? storedResponse.asByteArray()
				: Base64.getDecoder().decode(storedResponse.jsonPath().getString(base64Path));
		Assert.assertTrue(Arrays.equals(stored, processed), "Stored document differs from processed document");
		assertMaskedOutput(original, result);
		softAssert.assertAll();
	}

	@Test(description = "tc_maskaadhaar_23 - Reject password protected Aadhaar PDF", priority = 23, groups = "regression")
	public void verifyPasswordProtectedAadhaarPdf() {
		MaskAadhaarOCRResponse.assertRejected(maskPage, MaskAadhaarOCRResponse.requiredFixture("passwordPdf", "pdfmaskedaadhaar/fixtures/password_protected.pdf"), gson);
	}

	@Test(description = "tc_maskaadhaar_13 - Verify upload of corrupted image file", priority = 13, groups = "regression")
	public void verifyCorruptedAadhaarPdf() {
		MaskAadhaarOCRResponse.assertRejected(maskPage, MaskAadhaarOCRResponse.requiredFixture("corruptPdf", "pdfmaskedaadhaar/fixtures/corrupt.pdf"), gson);
	}

	/* legacy test-local helper implementations removed; use MaskAadhaarOCRResponse helpers */
	/*
	private File requiredFixture(String key, String defaultRelativePath) {
		String override = System.getProperty("masking.fixture." + key);
		if ((override == null || override.trim().isEmpty()) && defaultRelativePath == null) {
			throw new SkipException("Set -Dmasking.fixture." + key + "=<filename in testdata/maskaadhaar>");
		}
		File file = override == null || override.trim().isEmpty()
				? new File(System.getProperty("user.dir"), TEST_DATA + defaultRelativePath)
				: new File(new File(System.getProperty("user.dir"), TEST_DATA + "maskaadhaar"), override);
		if (!file.isFile() || file.length() == 0) {
			throw new SkipException("Missing nonempty fixture: " + file.getAbsolutePath());
		}
		return file;
	}
	
	

	private MaskAadhaarOCRResponse successfulResponse(File file) {
		response = mask(file);
		Assert.assertEquals(response.statusCode(), 200, "Upload failed for " + file.getName());
		MaskAadhaarOCRResponse result = parseOcrResponse(file);
		Assert.assertTrue(result.isSuccess(), "Masking failed for " + file.getName() + ": " + result.getMsg());
		Assert.assertTrue(result.getMasked_image_base64() != null && !result.getMasked_image_base64().trim().isEmpty(),
				"Missing processed document");
		return result;
	}

	private void verifyMaskedFixture(File file) {
		MaskAadhaarOCRResponse result = successfulResponse(file);
		assertMaskedOutput(file, result);
		softAssert.assertAll();
	}

	private void assertRejectedFixture(File file) {
		response = mask(file);
		Assert.assertTrue(response.statusCode() >= 200 && response.statusCode() < 500,
				"Unexpected server error: HTTP " + response.statusCode());
		MaskAadhaarOCRResponse result = parseOcrResponse(file);
		Assert.assertFalse(result.isSuccess(), "Document was unexpectedly accepted");
		Assert.assertTrue(result.getMasked_image_base64() == null || result.getMasked_image_base64().trim().isEmpty(),
				"Rejected document returned processed content");
	}

	private Response mask(File file) {
		logger.info("Masking Aadhaar fixture: {}", file.getName());
		return maskPage.mask(file, true);
	}

	private String extractPdfText(File pdf) throws IOException, InterruptedException {
		Process process;
		try {
			process = new ProcessBuilder("pdftotext", "-layout", pdf.getAbsolutePath(), "-").redirectErrorStream(true)
					.start();
		} catch (IOException ex) {
			throw new SkipException("pdftotext is required for the copyable PDF test", ex);
		}
		byte[] output = process.getInputStream().readAllBytes();
		int exitCode = process.waitFor();
		Assert.assertEquals(exitCode, 0, "Could not extract text from " + pdf.getName());
		return new String(output, StandardCharsets.UTF_8);
	}

	private MaskAadhaarOCRResponse parseOcrResponse(File file) {
		MaskAadhaarOCRResponse parsed;
		try {
			parsed = gson.fromJson(response.asString(), MaskAadhaarOCRResponse.class);
		} catch (RuntimeException ex) {
			throw new AssertionError("Invalid OCR JSON for " + file.getName() + " (HTTP " + response.statusCode() + ")",
					ex);
		}
		Assert.assertNotNull(parsed, "Empty OCR response for " + file.getName());
		return parsed;
	}
	*/

}
