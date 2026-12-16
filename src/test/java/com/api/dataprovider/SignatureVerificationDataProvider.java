package com.api.dataprovider;

import org.testng.annotations.DataProvider;
import com.api.models.request.ocr.SignatureVerificationRequest;
import com.api.utility.SignatureVerificationFixtures;

public class SignatureVerificationDataProvider {
    @DataProvider(name = "verificationCases")
    public static Object[][] verificationCases() throws Exception {
        SignatureVerificationFixtures files = new SignatureVerificationFixtures();
        String[][] cases = {
        {"tc_sig_01_baseline","baseline"},
        {"tc_sig_03_envelope","success"},
        {"tc_sig_17_confidence","confidence"},
        {"tc_sig_12_pdf","pdf"},
        {"tc_sig_04_trace_success","trace"},
        {"tc_sig_05_default","default"},
        {"tc_sig_05_breakdown","breakdown"},
        {"tc_sig_06_threshold_0","0"},
        {"tc_sig_06_threshold_10","10"},
        {"tc_sig_06_threshold_50","50"},
        {"tc_sig_06_threshold_50_26","50.26"},
        {"tc_sig_06_threshold_51","51"},
        {"tc_sig_06_threshold_100","100"},
        {"tc_sig_06_observed_boundary","55.86"},
        {"tc_sig_06_above_observed_boundary","55.87"},
        {"tc_sig_06_invalid_negative","-1"},
        {"tc_sig_06_invalid_high","105"},
        {"tc_sig_06_invalid_text","abc"},
        {"tc_sig_08_missing_candidate","missing_candidate"},
        {"tc_sig_08_missing_reference","missing_reference"},
        {"tc_sig_08_empty_form","empty"},
        {"tc_sig_08_reference_corrupt","reference_corrupt"},
        {"tc_sig_09_corrupt","corrupt"},
        {"tc_sig_09_nonimage","text"},
        {"tc_sig_09_oversized","oversized"},
        {"tc_sig_10_reference_blank","reference_blank"},
        {"tc_sig_10_blank","blank"},
        {"tc_sig_10_low_resolution","tiny"},
        {"tc_sig_11_self_comparison","self"},
        {"tc_sig_13_missing_auth","noauth"}
    };

        Object[][] rows = new Object[cases.length][];
        for (int i = 0; i < cases.length; i++) {
            String variant = cases[i][1];
            SignatureVerificationRequest request = new SignatureVerificationRequest(files.getCandidate(), files.getReference());
            int expectedStatus = 200;
            if (variant.matches("-?\\d+(\\.\\d+)?") || variant.equals("abc")) {
                request.setThreshold(variant);
                if (variant.equals("-1") || variant.equals("105") || variant.equals("abc")) expectedStatus = 400;
            }
            switch (variant) {
                case "missing_candidate": request.setCandidateSignature(null); expectedStatus = 400; break;
                case "missing_reference": request.setReferenceSignature(null); expectedStatus = 400; break;
                case "empty": request.setCandidateSignature(null); request.setReferenceSignature(null); expectedStatus = 400; break;
                case "corrupt": request.setCandidateSignature(files.getCorrupt()); expectedStatus = 400; break;
                case "reference_corrupt": request.setReferenceSignature(files.getCorrupt()); expectedStatus = 400; break;
                case "text": request.setCandidateSignature(files.getText()); expectedStatus = 400; break;
                case "oversized": request.setCandidateSignature(files.getOversized()); expectedStatus = 400; break;
                case "blank": request.setCandidateSignature(files.getBlank()); expectedStatus = 422; break;
                case "reference_blank": request.setReferenceSignature(files.getBlank()); expectedStatus = 422; break;
                case "tiny": request.setCandidateSignature(files.getTiny()); expectedStatus = 422; break;
                case "self": request.setReferenceSignature(files.getCandidate()); break;
                case "pdf": request.setCandidateSignature(files.getPdf()); break;
                case "noauth": request.setAuthenticated(false); expectedStatus = 401; break;
                case "breakdown": request.setIncludeBreakdown(true); break;
                default: break;
            }
            rows[i] = new Object[] { cases[i][0], request, expectedStatus, variant };
        }
        return rows;
    }
}
