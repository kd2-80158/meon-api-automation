package com.api.pages;

import java.io.File;
import com.api.models.request.ocr.SignatureVerificationRequest;
import com.api.models.response.ocr.SignatureVerificationResponse;
import com.google.gson.Gson;
import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

/** Isolated request specification: validates TLS and never logs credentials or image bytes. */
public class SignatureVerificationPage {
    private String mime(File f) {
        String name=f.getName().toLowerCase();
        return name.endsWith(".png")?"image/png":name.endsWith(".pdf")?"application/pdf":name.endsWith(".jpg")||name.endsWith(".jpeg")?"image/jpeg":"application/octet-stream";
    }
    public SignatureVerificationResponse parse(Response response) {
        return new Gson().fromJson(response.asString(), SignatureVerificationResponse.class);
    }

    /** No authorization or file data is sent over plaintext. */
    public Response probeInsecureTransport() {
        return RestAssured.given().noFilters().redirects().follow(false)
            .config(RestAssured.config().httpClient(HttpClientConfig.httpClientConfig()
                .setParam("http.connection.timeout",15000).setParam("http.socket.timeout",15000)))
            .post("http://ocr-uat.meon.co.in/api/v1/signature/verify");
    }

    public Response verify(SignatureVerificationRequest payload) {
        File candidate = payload.getCandidateSignature();
        File reference = payload.getReferenceSignature();
        RequestSpecification request = RestAssured.given().noFilters().baseUri("https://ocr-uat.meon.co.in")
            .config(RestAssured.config().httpClient(HttpClientConfig.httpClientConfig()
                .setParam("http.connection.timeout",15000).setParam("http.socket.timeout",60000)))
            .accept("application/json");
        if (payload.isAuthenticated()) request.header("Authorization", "Bearer " + com.api.utility.SignatureVerificationAuthentication.getToken());
        if (candidate != null) request.multiPart("candidate_signature", candidate, mime(candidate));
        if (reference != null) request.multiPart("reference_signature", reference, mime(reference));
        if (payload.getThreshold() != null) request.multiPart("threshold", payload.getThreshold());
        if (payload.getIncludeBreakdown() != null) request.multiPart("include_breakdown", payload.getIncludeBreakdown().toString());
        if(candidate == null && reference == null && payload.getThreshold() == null && payload.getIncludeBreakdown() == null) request.multiPart("qa_empty_form", "");
        return request.post("/api/v1/signature/verify");
    }
}
