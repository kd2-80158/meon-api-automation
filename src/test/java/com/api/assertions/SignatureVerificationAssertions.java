package com.api.assertions;

import java.util.*;
import org.testng.Reporter;
import org.testng.SkipException;
import com.api.models.request.ocr.SignatureVerificationRequest;
import com.api.models.response.ocr.SignatureVerificationResponse;
import com.api.models.response.ocr.SignatureVerificationResponse.*;
import com.api.utility.Severity;
import com.api.utility.SeveritySoftAssert;
import com.google.gson.JsonParser;
import io.restassured.response.Response;

/** Contract checks are independent from transport and test orchestration. */
public final class SignatureVerificationAssertions {
    private SignatureVerificationAssertions() { }

    public static void verify(Response http, SignatureVerificationResponse body,
            SignatureVerificationRequest request, int expectedStatus, String variant, SeveritySoftAssert check) {
        Map<String,Object> evidence = new LinkedHashMap<>();
        evidence.put("http_status", http.statusCode());
        evidence.put("elapsed_ms", http.time());
        evidence.put("response", JsonParser.parseString(http.asString()));
        if (Reporter.getCurrentTestResult() != null) Reporter.getCurrentTestResult().setAttribute("evidence", evidence);
        if (http.statusCode() == 401 && expectedStatus != 401)
            throw new SkipException("Provided authentication rejected; functional case blocked");
        check.assertEquals(http.statusCode(), expectedStatus, Severity.HIGH, "HTTP contract");
        check.assertNotNull(body, Severity.HIGH, "Response object exists");
        if (body == null) return;
        if (expectedStatus == 200 && http.statusCode() == 200) {
            if ("success".equals(variant)) envelope(body, 200, true, check);
            if ("trace".equals(variant)) uuid(body.getRequestId(), check);
            Data data = body.getData();
            if ("success".equals(variant) || "trace".equals(variant)) return;
            if ("confidence".equals(variant) || "default".equals(variant) || "breakdown".equals(variant)) {
                check.assertNotNull(data, Severity.HIGH, "data object present");
                if (data == null) return;
                if ("confidence".equals(variant)) check.assertNotNull(data.getConfidenceLevel(), Severity.MEDIUM, "Standard response contains confidence_level");
                if ("default".equals(variant)) check.assertFalse(data.hasInternalBreakdown(), Severity.MEDIUM, "Diagnostics hidden by default");
                if ("breakdown".equals(variant)) diagnostics(data.getDiagnostics(), check);
                return;
            }
            successData(data, request, variant, check);
        } else if (expectedStatus != 200) {
            envelope(body, expectedStatus, false, check);
            if (expectedStatus != 401) {
                check.assertNotNull(body.getErrorCode(), Severity.HIGH, "Error code present");
                List<String> codes = expectedStatus == 422
                    ? Arrays.asList("SIGNATURE_NOT_DETECTED", "BLANK_IMAGE")
                    : Arrays.asList("INVALID_REQUEST", "UNSUPPORTED_MEDIA_TYPE");
                if (body.getErrorCode() != null)
                    check.assertTrue(codes.contains(body.getErrorCode()), Severity.HIGH, "Defined error_code");
            }
        }
    }

    private static void successData(Data data, SignatureVerificationRequest request, String variant, SeveritySoftAssert check) {
        check.assertNotNull(data, Severity.HIGH, "data object present");
        if (data == null) return;
        check.assertNotNull(data.getMatch(), Severity.HIGH, "data.is_match present");
        check.assertNotNull(data.getDecision(), Severity.HIGH, "data.decision present");
        check.assertNotNull(data.getMatchingScore(), Severity.HIGH, "data.matching_score present");
        check.assertNotNull(data.getMatchingThreshold(), Severity.HIGH, "data.matching_threshold present");
        check.assertNotNull(data.getProcessingTimeMs(), Severity.HIGH, "data.processing_time_ms present");
        if (data.getMatchingScore() != null && data.getMatchingThreshold() != null
                && data.getMatch() != null && data.getDecision() != null) {
            double score = data.getMatchingScore(), threshold = data.getMatchingThreshold();
            check.assertTrue(Double.isFinite(score) && score >= 0 && score <= 100, Severity.HIGH, "Score is finite within [0,100]");
            check.assertEquals(data.getDecision(), score >= threshold ? "MATCH" : "NO_MATCH", Severity.HIGH, "Decision follows returned score and threshold");
            check.assertTrue(data.getMatch() == (score >= threshold), Severity.HIGH, "is_match consistent with decision");
            double requested = request.getThreshold() == null ? 75 : Double.parseDouble(request.getThreshold());
            check.assertTrue(Math.abs(threshold - requested) < 0.000001, Severity.HIGH, "Requested/default threshold applied");
            if ("self".equals(variant)) check.assertTrue(score >= 99 && data.getMatch(), Severity.HIGH, "Identical file comparison near 100 and MATCH");
        }
        if ("confidence".equals(variant)) check.assertNotNull(data.getConfidenceLevel(), Severity.MEDIUM, "Standard response contains confidence_level");
        if ("default".equals(variant)) check.assertFalse(data.hasInternalBreakdown(), Severity.MEDIUM, "Diagnostics hidden by default");
        if ("breakdown".equals(variant)) diagnostics(data.getDiagnostics(), check);
    }

    private static void diagnostics(Diagnostics diagnostics, SeveritySoftAssert check) {
        check.assertNotNull(diagnostics, Severity.MEDIUM, "Diagnostics returned when explicitly requested");
        if (diagnostics == null) return;
        check.assertNotNull(diagnostics.getModelVersion(), Severity.MEDIUM, "Diagnostics model_version present");
        Map<String, Feature> features = diagnostics.getFeatureBreakdown();
        check.assertNotNull(features, Severity.MEDIUM, "Structured feature_breakdown present");
        if (features == null) return;
        double sum = 0;
        for (String name : Arrays.asList("signet", "hog", "skeleton", "horizontal_projection", "vertical_projection", "aspect_ratio", "ink_density")) {
            Feature feature = features.get(name);
            check.assertNotNull(feature, Severity.MEDIUM, "Breakdown contains " + name);
            if (feature == null) continue;
            check.assertNotNull(feature.getScore(), Severity.MEDIUM, "Feature score present");
            check.assertNotNull(feature.getWeight(), Severity.MEDIUM, "Feature weight present");
            if (feature.getWeight() != null) sum += feature.getWeight();
        }
        check.assertTrue(Math.abs(sum - 1) < 0.00001, Severity.MEDIUM, "Feature weights sum to one");
    }

    private static void envelope(SignatureVerificationResponse body, int code, boolean success, SeveritySoftAssert check) {
        check.assertNotNull(body.getCode(), Severity.HIGH, "Envelope code present");
        check.assertNotNull(body.getStatus(), Severity.HIGH, "Envelope status present");
        check.assertNotNull(body.getSuccess(), Severity.HIGH, "Envelope success present");
        check.assertNotNull(body.getMsg(), Severity.HIGH, "Envelope msg present");
        if (body.getCode() != null) check.assertEquals(body.getCode().intValue(), code, Severity.HIGH, "Envelope code equals HTTP");
        if (body.getStatus() != null) check.assertEquals(body.getStatus(), success ? "success" : "failure", Severity.HIGH, "Envelope status");
        if (body.getSuccess() != null) check.assertTrue(body.getSuccess() == success, Severity.HIGH, "Envelope success flag");
        uuid(body.getRequestId(), check);
    }

    private static void uuid(String value, SeveritySoftAssert check) {
        boolean valid = false;
        try { valid = UUID.fromString(value).toString().equals(value.toLowerCase()); } catch (Exception ignored) { }
        check.assertTrue(valid, Severity.MEDIUM, "request_id is UUID");
    }
}
