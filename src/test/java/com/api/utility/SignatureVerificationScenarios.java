package com.api.utility;

import java.util.*;
import org.testng.*;
import com.api.dataprovider.SignatureVerificationDataProvider;
import com.api.models.request.ocr.SignatureVerificationRequest;
import com.api.models.response.ocr.SignatureVerificationResponse;
import com.api.pages.SignatureVerificationPage;
import com.api.assertions.SignatureVerificationAssertions;
import com.google.gson.JsonParser;
import io.restassured.response.Response;

/** Groups request variants into the seventeen spreadsheet cases without hiding subcase failures. */
public final class SignatureVerificationScenarios {
    private final SignatureVerificationPage page;
    private final Object[][] rows;

    public SignatureVerificationScenarios() throws Exception {
        this(new SignatureVerificationPage(), SignatureVerificationDataProvider.verificationCases());
    }

    public SignatureVerificationScenarios(SignatureVerificationPage page, Object[][] rows) {
        this.page = page;
        this.rows = rows;
    }

    public void verify(String caseId, SeveritySoftAssert check) throws Exception {
        ITestResult test = Reporter.getCurrentTestResult();
        test.setAttribute("spreadsheet_case", caseId);
        com.api.reporting.TestExecutionContext.get().setTestCaseId(caseId);
        if (caseId.equals("tc_sig_02")) pending("Hold", "Labeled independent same-signer samples and acceptance criteria required.");
        if (caseId.equals("tc_sig_07")) pending("Not Executed", "preprocess is not defined in the supplied request contract; supported behavior must be clarified.");
        if (caseId.equals("tc_sig_15")) pending("Not Executed", "Controlled inference-worker fault injection required; no outage induced.");
        if (caseId.equals("tc_sig_14")) { verifyTransport(check); return; }
        if (caseId.equals("tc_sig_16")) {
            SignatureVerificationFixtures files = new SignatureVerificationFixtures();
            new SignatureVerificationPerformance(page,
                new SignatureVerificationRequest(files.getCandidate(), files.getReference()), check).verifyLatency();
            return;
        }
        List<Map<String,Object>> subcases = new ArrayList<>();
        for (Object[] row : rows) {
            String variantId = (String) row[0];
            // Traceability needs both success and error response UUIDs, separately from error-envelope compliance.
            if (!(variantId.startsWith(caseId + "_") || (caseId.equals("tc_sig_04") && variantId.equals("tc_sig_08_missing_candidate")))) continue;
            SignatureVerificationRequest request = (SignatureVerificationRequest) row[1];
            Response http = page.verify(request);
            Map<String,Object> detail = new LinkedHashMap<>();
            detail.put("variant", caseId.equals("tc_sig_04") && variantId.equals("tc_sig_08_missing_candidate") ? "tc_sig_04_error_request_id" : variantId); detail.put("http_status", http.statusCode()); detail.put("elapsed_ms", http.time());
            subcases.add(detail); test.setAttribute("evidence", subcases);
            try {
                detail.put("response", JsonParser.parseString(http.asString()));
                SignatureVerificationResponse body = page.parse(http);
                if (caseId.equals("tc_sig_04")) {
                    check.assertEquals(http.statusCode(), (Integer) row[2], Severity.HIGH, variantId + ": HTTP contract");
                    boolean valid = false;
                    try { valid = UUID.fromString(body.getRequestId()).toString().equals(body.getRequestId().toLowerCase()); } catch (Exception ignored) { }
                    check.assertTrue(valid, Severity.MEDIUM, variantId + ": request_id is UUID");
                } else {
                    SeveritySoftAssert variantChecks = new SeveritySoftAssert();
                    try {
                        SignatureVerificationAssertions.verify(http, body, request, (Integer) row[2], (String) row[3], variantChecks);
                        variantChecks.assertAll();
                    } catch (AssertionError failure) {
                        detail.put("finding", failure.getMessage());
                        check.assertFail(Severity.HIGH, variantId + ": " + failure.getMessage());
                    }
                }
            } catch (SkipException blocked) {
                detail.put("blocked", blocked.getMessage());
                throw blocked;
            } catch (RuntimeException malformed) {
                detail.put("finding", "Response could not be deserialized into the contract POJO");
                check.assertFail(Severity.HIGH, variantId + ": invalid response structure; HTTP " + http.statusCode());
            } finally { test.setAttribute("evidence", subcases); }
        }
        check.assertTrue(!subcases.isEmpty(), Severity.HIGH, "Mapped request variants exist for " + caseId);
        check.assertAll();
        if (caseId.equals("tc_sig_04")) pending("Hold", "UUIDs checked in success/error responses; backend log correlation still requires server log access.");
        if (caseId.equals("tc_sig_13")) pending("Hold", "Missing-auth check passed; invalid/expired token fixtures remain unverified.");
    }

    private void verifyTransport(SeveritySoftAssert check) {
        Response http = page.probeInsecureTransport();
        Map<String,Object> evidence = new LinkedHashMap<>();
        evidence.put("http_status", http.statusCode()); evidence.put("location", http.header("Location"));
        evidence.put("note", "Empty plaintext request only: no credentials or signature data transmitted.");
        Reporter.getCurrentTestResult().setAttribute("evidence", evidence);
        boolean secureRedirect = Arrays.asList(301,302,307,308).contains(http.statusCode())
            && http.header("Location") != null && http.header("Location").startsWith("https://ocr-uat.meon.co.in/");
        boolean transportRejected = http.statusCode() == 426;
        check.assertTrue(secureRedirect || transportRejected, Severity.HIGH, "HTTP entry redirects to HTTPS or explicitly requires a transport upgrade");
        check.assertAll();
    }

    private static void pending(String status, String reason) {
        Reporter.getCurrentTestResult().setAttribute("case_status", status);
        throw new SkipException(reason);
    }
}
