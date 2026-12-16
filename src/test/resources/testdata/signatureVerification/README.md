# Signature image-pair variation test

`VerifySignatureTest_OCR.verifyMultipleSignatureImages` is one TestNG test method using `SignatureVerificationImageDataProvider`. It targets `/api/v1/signature/verify`, not the single-image `/api/classify-signature` endpoint. The assertions use the existing verification request/response POJOs and nullable response fields.

Seven supplied originals produce 49 data rows:

| Scenario | Rows | Candidate / reference | Expected at threshold 75 |
|---|---:|---|---|
| Exact same image | 7 | Same original file in both fields | MATCH; score >=99 |
| Different signatures | 7 | Next source in manifest versus current source | NO_MATCH |
| Different orientation | 14 | Expanded-canvas 15° and 90° rotations versus original | MATCH |
| Lighting issue | 14 | 65% brightness and 120% brightness versus original | MATCH |
| Cropping | 7 | Up to 5% edge-background trimming versus original | MATCH |

Expectations are declared in `scenarios.json` before execution. They are QA robustness acceptance targets, not derived from API output and not evidence of signer identity. Ninety-degree rotation support is being tested as a target; the API contract does not explicitly guarantee it. Different-file labels refer to the supplied visibly distinct samples and need owner confirmation if used as a formal accuracy benchmark. This ring of seven negative pairs is not exhaustive all-pairs accuracy testing.

Cropping protects pixels below luminance 110 plus a two-pixel margin; it does not deliberately remove strokes. It fails fixture setup if no protected crop is possible. This is a synthetic background-crop scenario, not severe stroke-removal or OCR detection testing. Transformation code composites transparent PNGs on white, uses a larger canvas for rotation, and writes generated PNGs only under target. Original files remain unchanged.

## Structure

- `tests/ocr/VerifySignatureTest_OCR`: thin request/validation orchestration; one @Test method.
- `dataprovider/SignatureVerificationImageDataProvider`: pairs, expected labels, threshold and unique scenario IDs.
- `utility/SignatureImageVariations`: deterministic fixture generation.
- `assertions/SignatureVerificationImageAssertions`: fixture checks, API success, expected MATCH/NO_MATCH, score/threshold consistency and evidence.
- `models/request/ocr/SignatureVerificationRequest`, `models/response/ocr/SignatureVerificationResponse`, `pages/SignatureVerificationPage`: reused POM components.
- `testdata/signatureVerification/originals`: seven files from the supplied ZIP; macOS resource-fork entries excluded.

Run `src/test/resources/signature-verification-images.xml` using TestNG directly from Eclipse. Authentication is acquired once in @BeforeClass from the existing OCR company_id/email/password in config/config.json through /get_token. SIGNATURE_VERIFY_TOKEN (environment) or signature.verify.token (Java property) remain optional overrides. Missing/invalid authentication now reports one setup failure rather than repeatedly skipping every image row. Maven preparation and classpath instructions are in the project-level SIGNATURE_VERIFICATION_QA.md. This focused suite leaves the existing 17 spreadsheet-contract tests separate.

Evidence is written to `target/signature-verification-variations/results.json`, with the parent case `tc_signature_01` and a separate variant ID for every pair. It records filenames, expected match, actual score/decision, status, request_id, and timing. No token or signature bytes are logged; no report email is sent. Existing result JSON is archived before a subsequent run.
