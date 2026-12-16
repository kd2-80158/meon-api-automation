package com.api.utility;

import java.net.URI;
import com.api.pages.OcrAuthenticationPage;
import com.api.models.request.ocr.GenerateTokenOCRRequest;
import com.api.pojos.BaseURL;

/** Optional runtime override; otherwise acquire one token per JVM using project OCR config. */
public final class SignatureVerificationAuthentication {
    private static String generatedToken;
    private SignatureVerificationAuthentication() { }

    public static synchronized String getToken() {
        String override = System.getProperty("signature.verify.token");
        if(override==null || override.isBlank()) override=System.getenv("SIGNATURE_VERIFY_TOKEN");
        if(override!=null && !override.isBlank()) return override.trim();
        if(generatedToken!=null) return generatedToken;
        BaseURL config=JSONUtility.getOcr();
        if(config==null || config.getUrl()==null)
            throw new IllegalStateException("OCR configuration missing from config/config.json.");
        URI target=URI.create(config.getUrl());
        if(!"https".equalsIgnoreCase(target.getScheme()) || !"ocr-uat.meon.co.in".equalsIgnoreCase(target.getHost())
                || target.getUserInfo()!=null || (target.getPort()!=-1 && target.getPort()!=443))
            throw new IllegalStateException("Signature tests require the OCR UAT HTTPS URL in config/config.json.");
        if(blank(config.getCompany_id()) || blank(config.getEmail()) || blank(config.getPassword()))
            throw new IllegalStateException("Configure OCR company_id, email and password in config/config.json, or provide SIGNATURE_VERIFY_TOKEN.");
        generatedToken=new OcrAuthenticationPage().generateToken(
            new GenerateTokenOCRRequest(config.getCompany_id(),config.getEmail(),config.getPassword()));
        return generatedToken;
    }
    private static boolean blank(String value) { return value==null || value.isBlank(); }
}
