package com.api.assertions;

import java.io.File;
import java.util.*;
import org.testng.*;
import com.api.models.request.ocr.SignatureVerificationRequest;
import com.api.models.response.ocr.SignatureVerificationResponse;
import com.api.models.response.ocr.SignatureVerificationResponse.Data;
import com.api.utility.*;
import com.google.gson.JsonParser;
import io.restassured.response.Response;

public final class SignatureVerificationImageAssertions {
    private SignatureVerificationImageAssertions() { }
    public static SignatureVerificationRequest request(String scenario,File candidate,File reference,double threshold,SeveritySoftAssert check) {
        Reporter.getCurrentTestResult().setAttribute("spreadsheet_case","tc_signature_01");
        for(File file:new File[]{candidate,reference}) {
            check.assertNotNull(file,Severity.CRITICAL,"Signature fixture is not null");
            if(file!=null)check.assertTrue(file.isFile()&&file.length()>0,Severity.CRITICAL,"Signature fixture exists and is nonempty: "+file.getName());
        }
        check.assertAll();
        SignatureVerificationRequest request=new SignatureVerificationRequest(candidate,reference);
        request.setThreshold(Double.toString(threshold));return request;
    }
    public static void verify(String scenario,Response response,SignatureVerificationResponse body,
            SignatureVerificationRequest request,boolean expectedMatch,boolean exact,SeveritySoftAssert check) {
        ITestResult result=Reporter.getCurrentTestResult();result.setAttribute("spreadsheet_case","tc_signature_01");
        Map<String,Object> evidence=new LinkedHashMap<>();
        evidence.put("scenario",scenario);evidence.put("candidate",request.getCandidateSignature().getName());
        evidence.put("reference",request.getReferenceSignature().getName());evidence.put("expected_match",expectedMatch);
        evidence.put("threshold",request.getThreshold());evidence.put("http_status",response.statusCode());evidence.put("elapsed_ms",response.time());
        evidence.put("response",JsonParser.parseString(response.asString()));result.setAttribute("evidence",evidence);
        if(response.statusCode()==401) throw new SkipException("Provided authentication rejected; image comparison blocked");
        SignatureVerificationAssertions.verify(response,body,request,200,"baseline",check);
        if(body!=null)check.assertTrue(Boolean.TRUE.equals(body.getSuccess()),Severity.CRITICAL,scenario+": API processing must succeed for both MATCH and NO_MATCH");
        if(body!=null&&body.getData()!=null) {
            Data data=body.getData();check.assertTrue(Boolean.valueOf(expectedMatch).equals(data.getMatch()),Severity.HIGH,scenario+": expected is_match="+expectedMatch);
            check.assertEquals(data.getDecision(),expectedMatch?"MATCH":"NO_MATCH",Severity.HIGH,scenario+": expected decision");
            if(exact&&data.getMatchingScore()!=null)check.assertTrue(data.getMatchingScore()>=99,Severity.HIGH,scenario+": identical image score near 100");
            if(scenario.endsWith("_CROP_BACKGROUND") && data.getMatchingScore()!=null)
                check.assertTrue(data.getMatchingScore() < 100, Severity.HIGH,
                        scenario+": cropped/adulterated image must not receive a perfect 100 score");
        }
        // Common checks also capture their own evidence; retain image-pair context for this invocation.
        result.setAttribute("evidence",evidence);
    }
}
