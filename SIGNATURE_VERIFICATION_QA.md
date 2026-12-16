# Signature verification API contract tests

Endpoint: `https://ocr-uat.meon.co.in/api/v1/signature/verify`

## Run

Use Java 11+ and Maven. The signature tests automatically obtain a token using the existing OCR UAT credentials in config/config.json. `SIGNATURE_VERIFY_TOKEN` (environment) or `signature.verify.token` (Java property) are optional overrides. Never commit or print the token. Override fixture paths with Java properties `signature.candidate` and `signature.reference` if necessary.

```sh
mvn -q -DskipTests test-compile dependency:build-classpath -Dmdep.outputFile=target/signature-classpath.txt
java -cp "target/test-classes:target/classes:$(cat target/signature-classpath.txt)" org.testng.TestNG -d target/signature-testng-report src/test/resources/signature-verification.xml
```

The dedicated listener writes local evidence only; it does not invoke the existing listener that sends report emails. The default suite and existing unfinished VerifySignatureTest_OCR are unchanged. TLS certificate validation remains enabled and multipart MIME types are explicit; Rest Assured calculates the boundary.

## Files

- `src/test/java/com/api/tests/ocr/SignatureVerificationContractTest.java`: Thin TestNG orchestration extending existing BaseTest; delegates to page objects and reusable assertions.
- `src/test/java/com/api/pages/SignatureVerificationPage.java`: isolated multipart client.
- `src/test/java/com/api/listeners/SignatureVerificationEvidenceListener.java`: sanitized response evidence.
- `src/test/resources/signature-verification.xml`: focused suite.
- `target/signature-verification-evidence/results.json`: HTTP results, request IDs, response bodies and timings; no token or signature bytes.
- `target/signature-verification-evidence/report.html`: readable evidence report.
- `target/signature-testng-report/index.html`: TestNG report.

Generated fixtures are under target only. The PDF embeds the supplied candidate image. The oversized fixture is a valid PNG over the 10 MB limit confirmed by the runtime response. Negative fixtures include empty files, non-image bytes, blank images and a 1x1 blank image.

## Run on 16 December 2026

31 TestNG invocations: 14 pass, 17 fail. The performance invocation contains 20 sequential and 5 concurrent requests. Multiple failed invocations share the same contract defect; these are not 17 distinct bugs.

Core supplied-pair score: 55.86. Default 75 gives NO_MATCH; threshold 10 gives MATCH. Equality threshold 55.86 gives MATCH, threshold 55.87 gives NO_MATCH. Identical-file comparison gives 100. PDF/PNG comparison succeeds with score 56.23. The top-level success envelope and default diagnostics gating now pass.

Findings:
1. Opt-in diagnostics are under data.breakdown instead of data.diagnostics, and model_version is absent.
2. Validation responses use status=error rather than failure and omit error_code.
3. Valid blank images return 400 instead of the required 422, for both candidate and reference.
4. confidence_level is absent from success data.
5. Plain HTTP serves application responses without an HTTPS redirect. A separate empty unauthenticated POST returned 401; no credentials or signatures were sent over plaintext. Authenticated plaintext acceptance was not tested.
6. Combined 25-request end-to-end p95 was 4416 ms (max 7053 ms), exceeding the sheet's 2000 ms target. Network/client overhead is included; server processing was approximately 1250–1463 ms.

Limitations: signer accuracy requires labeled independent same-signer/different-signer samples; backend log correlation was unavailable; preprocess is not defined in the supplied request table; upstream outage requires controlled fault injection; invalid and expired token variants were not executed. These limitations are explicit in the updated sheet. The supplied pair is not labeled as distinct signers, and a threshold override does not establish identity or model accuracy.

Sheet: https://docs.google.com/spreadsheets/d/1BGEF7OqNoMwhYSGues2rIF_eOmVcOg4ZrBaeuDL6eoQ/edit?gid=2035505488#gid=2035505488


## Project architecture and refactor

The existing architecture separates BaseTest (Gson, severity-aware soft assertions, HTTP status reporting), BaseService/AuthService (shared transport/authentication), models/request and models/response (POJOs), dataprovider (TestNG input cases), pages (API/browser interactions), utility/assertions (reusable helpers), and listeners/reporting (execution evidence).

The signature implementation follows the existing SignatureOCRPage pattern for multipart traffic. It does not change shared BaseService/AuthService or the user's unfinished VerifySignatureTest_OCR. The shared BaseService installs global logging filters; this endpoint keeps credential/file logging disabled. The dedicated evidence listener is retained because the standard TestListener automatically emails reports.

Flow: external DataProvider → SignatureVerificationRequest → SignatureVerificationPage → SignatureVerificationResponse → SignatureVerificationAssertions → local evidence listener.

Responsibilities:
- `models/request/ocr/SignatureVerificationRequest`: multipart file references, optional threshold/breakdown flag, authentication presence for negative tests. Threshold stays String so nonnumeric negative cases can be represented. Credentials are supplied only at runtime.
- `models/response/ocr/SignatureVerificationResponse`: typed envelope, data, diagnostics and feature POJOs; nullable Boolean/Integer/Double/Long values preserve missing-field detection. SerializedName maps snake_case JSON fields.
- `dataprovider/SignatureVerificationDataProvider`: the same 30 case IDs, request variants and expected HTTP statuses.
- `utility/SignatureVerificationFixtures`: source fixture paths, generated malformed/blank/oversized/PDF files.
- `pages/SignatureVerificationPage`: multipart encoding, MIME types, endpoint and typed response deserialization.
- `assertions/SignatureVerificationAssertions`: structural and decision/error-contract checks using the existing SeveritySoftAssert.
- `utility/SignatureVerificationPerformance`: the existing bounded latency measurement and its evidence.
- `tests/ocr/SignatureVerificationContractTest`: setup and test orchestration only.

Validation after refactoring: Maven test compilation passed. Offline replay of all 30 previously captured contract responses preserved every pass/fail outcome. Nullable-model checks confirmed absent fields remain null and explicit false/zero values are preserved. The existing live API and performance evidence was not overwritten or relabeled as a new execution; spreadsheet results remain the recorded live run.


## Spreadsheet-aligned reporting (17 cases)

The test class now declares exactly seventeen named @Test methods, tc_sig_01 through tc_sig_17, in spreadsheet order. Each method delegates to SignatureVerificationScenarios. Multi-input cases execute every variant, retain each request/response/finding as a sub-result, and aggregate failures under one spreadsheet case ID. The response assertions are scoped so a diagnostics/confidence failure does not incorrectly fail the separate top-level envelope case.

Cases 02 and 04 remain Hold pending labeled matching samples / backend log correlation. Cases 07 and 15 remain Not Executed pending a documented preprocessing contract / controlled upstream fault injection. TestNG represents these as skipped; the evidence listener retains the more precise spreadsheet status. Case 13 records the known missing-auth envelope failure and explicitly leaves invalid/expired-token coverage unverified. Case 14 performs only an empty unauthenticated plaintext request; credentials and signatures are never sent over HTTP.

Verification: all seventeen actual test methods were executed against the saved responses using an injected offline page object. The case-level mapping was exactly 4 Pass, 9 Fail, 2 Hold, 2 Not Executed, with seventeen unique IDs matching the sheet. This was an offline refactor verification, not a new live API run. Historical live responses and the spreadsheet actual results remain unchanged. The listener archives an existing results.json before a new live run and supports a separate output via signature.evidence.path.

A single misspelled assertion (asssertNotNull → assertNotNull) in the existing unfinished VerifySignatureTest_OCR was also corrected because it blocked project compilation; no other logic in that file was changed.


## Additional single data-driven image-pair test

VerifySignatureTest_OCR now contains one @Test method with SignatureVerificationImageDataProvider: seven supplied source files, 49 candidate/reference pairs, covering different signatures, 15/90-degree orientation, dim/bright lighting, identical files and background cropping. Request/response POJOs and the page object are reused; fixture generation and assertions remain outside the test method. Expectations and source filenames are in testdata/signatureVerification/scenarios.json. The focused suite is signature-verification-images.xml.

Live UAT execution on 16 December 2026: 33 Pass, 16 Fail, 0 Skipped. These are data-row outcomes, not sixteen unique product defects. See target/signature-verification-variations/report.html for per-pair scores, request IDs and failure interpretation. The existing seventeen spreadsheet-contract methods remain separate.


Authentication fix: Eclipse's 49 skipped image rows were caused by an absent SIGNATURE_VERIFY_TOKEN environment variable. Authentication now runs once during class setup, using OcrAuthenticationPage and the existing GenerateTokenOCRRequest/Response POJOs. The generated token is cached in memory only; token/credential payloads are not logged. An authenticated request obtains the token through SignatureVerificationAuthentication; intentionally unauthenticated negative requests omit it. No shared AuthService or SessionUtility logging behavior was changed. Verified with the environment override absent: token acquisition/cache succeeded, then one identical-image comparison returned HTTP 200, MATCH, score 100.0 (request_id 99a2b1c7-1b32-4e95-a85d-4f50dc227753). This smoke check does not replace the historical 49-pair results.
