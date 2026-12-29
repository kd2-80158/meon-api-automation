package com.api.pages;

import java.io.File;
import com.api.base.AuthService;
import com.api.utility.JSONUtility;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

/** Transport layer for the Aadhaar masking endpoint. */
public class MaskAadhaarOCRPage {
    private final String baseUri = JSONUtility.getOcr().getUrl();

    public Response mask(File file, boolean debug) {
        return RestAssured.given().relaxedHTTPSValidation().baseUri(baseUri)
                .contentType(ContentType.MULTIPART).multiPart("file", file)
                .multiPart("debug", debug).post(AuthService.BASE_PATH_OCR_MASK_AADHAAR);
    }
}
