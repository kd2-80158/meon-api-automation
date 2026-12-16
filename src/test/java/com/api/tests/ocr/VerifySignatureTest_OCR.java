package com.api.tests.ocr;

import java.io.File;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;
import com.api.base.BaseTest;
import com.api.pages.SignatureVerificationPage;
import com.api.models.request.ocr.SignatureVerificationRequest;
import com.api.dataprovider.SignatureVerificationImageDataProvider;
import com.api.assertions.SignatureVerificationImageAssertions;
import com.api.utility.LoggerUtility;
import com.api.utility.Severity;

@Listeners(com.api.listeners.SignatureVerificationEvidenceListener.class)
public class VerifySignatureTest_OCR extends BaseTest {
	private SignatureVerificationPage signaturePage;
	private Logger logger;

	@BeforeMethod(alwaysRun = true)
	public void setup() {
		signaturePage = new SignatureVerificationPage();
		logger = LoggerUtility.getLogger(getClass());
	}

	@Test(description = "tc_signature_01 - Verify multiple signature pairs: different, orientation, lighting, exact and cropped", priority = 1, groups = {
			"e2e", "smoke", "sanity",
			"regression" }, dataProvider = "signatureVerificationImages", dataProviderClass = SignatureVerificationImageDataProvider.class)
	public void verifyMultipleSignatureImages(String scenario, File candidateSignature, File referenceSignature,
			boolean expectedMatch, double threshold, boolean exactImage) {
		softAssert.assertNotNull(candidateSignature, Severity.CRITICAL, "Candidate image is null: " + scenario);
		softAssert.assertNotNull(referenceSignature, Severity.CRITICAL, "Reference image is null: " + scenario);
		if (candidateSignature == null || referenceSignature == null) {
			softAssert.assertAll();
			return;
		}
		softAssert.assertTrue(candidateSignature.isFile() && candidateSignature.length() > 0, Severity.CRITICAL,
				"Candidate image is missing or empty: " + candidateSignature.getAbsolutePath());
		softAssert.assertTrue(referenceSignature.isFile() && referenceSignature.length() > 0, Severity.CRITICAL,
				"Reference image is missing or empty: " + referenceSignature.getAbsolutePath());
		if (!candidateSignature.isFile() || !referenceSignature.isFile()
				|| candidateSignature.length() == 0 || referenceSignature.length() == 0) {
			softAssert.assertAll();
			return;
		}
		logger.info("Running signature verification scenario={} candidate={} reference={} expectedMatch={} threshold={}",
				scenario, candidateSignature.getName(), referenceSignature.getName(), expectedMatch, threshold);
		SignatureVerificationRequest request = SignatureVerificationImageAssertions.request(scenario,
				candidateSignature, referenceSignature, threshold, softAssert);
		response = signaturePage.verify(request);
		softAssert.assertNotNull(response, Severity.CRITICAL, "Response is null: " + scenario);
		if (response == null) {
			softAssert.assertAll();
			return;
		}
		logger.info("Signature verification scenario={} status={} response={}", scenario,
				response.getStatusCode(), response.asPrettyString());
		SignatureVerificationImageAssertions.verify(scenario, response, signaturePage.parse(response), request,
				expectedMatch, exactImage, softAssert);
		softAssert.assertAll();
	}
}
