package com.api.pages;

import com.api.models.request.ocr.GenerateTokenOCRRequest;
import com.api.models.response.ocr.GenerateTokenOCRResponse;
import com.google.gson.Gson;
import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.response.Response;

/** Uses the project's token POJOs without logging credential payloads or tokens. */
public class OcrAuthenticationPage {
    public String generateToken(GenerateTokenOCRRequest payload) {
        Response response = RestAssured.given().noFilters().redirects().follow(false)
            .baseUri("https://ocr-uat.meon.co.in")
            .config(RestAssured.config().httpClient(HttpClientConfig.httpClientConfig()
                .setParam("http.connection.timeout",15000).setParam("http.socket.timeout",30000)))
            .contentType("application/json").accept("application/json")
            .body(new Gson().toJson(payload)).post("/get_token");
        if(response.statusCode()!=200)
            throw new IllegalStateException("OCR token generation failed: HTTP " + response.statusCode() + "; check config/config.json OCR credentials.");
        GenerateTokenOCRResponse body;
        try { body = new Gson().fromJson(response.asString(),GenerateTokenOCRResponse.class); }
        catch(RuntimeException error) { throw new IllegalStateException("OCR token endpoint returned an invalid response."); }
        if(body==null || !body.isSuccess() || body.getToken()==null || body.getToken().isBlank())
            throw new IllegalStateException("OCR token response did not include a successful token.");
        return body.getToken();
    }
}
