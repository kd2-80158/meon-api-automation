package com.api.models.request.ocr;

import java.io.File;

/** Multipart request POJO. Threshold stays String to support invalid-input cases. */
public class SignatureVerificationRequest {
    private File candidateSignature;
    private File referenceSignature;
    private String threshold;
    private Boolean includeBreakdown;
    private boolean authenticated = true;

    public SignatureVerificationRequest() { }
    public SignatureVerificationRequest(File candidateSignature, File referenceSignature) {
        this.candidateSignature = candidateSignature;
        this.referenceSignature = referenceSignature;
    }
    public File getCandidateSignature() { return candidateSignature; }
    public void setCandidateSignature(File value) { candidateSignature = value; }
    public File getReferenceSignature() { return referenceSignature; }
    public void setReferenceSignature(File value) { referenceSignature = value; }
    public String getThreshold() { return threshold; }
    public void setThreshold(String value) { threshold = value; }
    public Boolean getIncludeBreakdown() { return includeBreakdown; }
    public void setIncludeBreakdown(Boolean value) { includeBreakdown = value; }
    public boolean isAuthenticated() { return authenticated; }
    public void setAuthenticated(boolean value) { authenticated = value; }
}
