package com.api.models.response.ocr;

import java.util.Map;
import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

/** Contract POJO uses nullable wrappers so missing values never silently become 0/false. */
public class SignatureVerificationResponse {
    private Integer code;
    private String status;
    private Boolean success;
    private String msg;
    @SerializedName("request_id") private String requestId;
    @SerializedName("error_code") private String errorCode;
    private Data data;

    public Integer getCode() { return code; }
    public String getStatus() { return status; }
    public Boolean getSuccess() { return success; }
    public String getMsg() { return msg; }
    public String getRequestId() { return requestId; }
    public String getErrorCode() { return errorCode; }
    public Data getData() { return data; }

    public static class Data {
        @SerializedName("is_match") private Boolean match;
        private String decision;
        @SerializedName("matching_score") private Double matchingScore;
        @SerializedName("matching_threshold") private Double matchingThreshold;
        @SerializedName("confidence_level") private String confidenceLevel;
        @SerializedName("processing_time_ms") private Long processingTimeMs;
        private Diagnostics diagnostics;
        // Preserve unexpected legacy internals solely to detect default-response leakage.
        private JsonElement breakdown;
        @SerializedName("feature_scores") private JsonElement featureScores;
        @SerializedName("feature_weights") private JsonElement featureWeights;
        public Boolean getMatch() { return match; }
        public String getDecision() { return decision; }
        public Double getMatchingScore() { return matchingScore; }
        public Double getMatchingThreshold() { return matchingThreshold; }
        public String getConfidenceLevel() { return confidenceLevel; }
        public Long getProcessingTimeMs() { return processingTimeMs; }
        public Diagnostics getDiagnostics() { return diagnostics; }
        public boolean hasInternalBreakdown() {
            return diagnostics != null || breakdown != null || featureScores != null || featureWeights != null;
        }
    }
    public static class Diagnostics {
        @SerializedName("model_version") private String modelVersion;
        @SerializedName("feature_breakdown") private Map<String, Feature> featureBreakdown;
        public String getModelVersion() { return modelVersion; }
        public Map<String, Feature> getFeatureBreakdown() { return featureBreakdown; }
    }
    public static class Feature {
        private Double score;
        private Double weight;
        public Double getScore() { return score; }
        public Double getWeight() { return weight; }
    }
}
