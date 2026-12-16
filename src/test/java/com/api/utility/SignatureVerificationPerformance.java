package com.api.utility;

import java.util.*;
import java.util.concurrent.*;
import org.testng.Reporter;
import com.api.pages.SignatureVerificationPage;
import com.api.models.request.ocr.SignatureVerificationRequest;
import com.google.gson.*;
import io.restassured.response.Response;

public final class SignatureVerificationPerformance {
    private final SignatureVerificationPage page;
    private final SignatureVerificationRequest request;
    private final SeveritySoftAssert softAssert;
    public SignatureVerificationPerformance(SignatureVerificationPage page,
            SignatureVerificationRequest request, SeveritySoftAssert softAssert) {
        this.page = page; this.request = request; this.softAssert = softAssert;
    }
    public void verifyLatency() throws Exception {
        List<Map<String,Object>> samples=new ArrayList<>();
        for(int i=0;i<20;i++) samples.add(latencySample());
        ExecutorService pool=Executors.newFixedThreadPool(5);
        try { List<Future<Map<String,Object>>> futures=new ArrayList<>();
            for(int i=0;i<5;i++)futures.add(pool.submit(this::latencySample));
            for(Future<Map<String,Object>> f:futures)samples.add(f.get(90,TimeUnit.SECONDS));
        }finally{pool.shutdownNow();}
        List<Long> times=new ArrayList<>();for(Map<String,Object> x:samples)times.add(((Number)x.get("elapsed_ms")).longValue());
        Collections.sort(times);long p95=times.get((int)Math.ceil(times.size()*.95)-1);
        Map<String,Object> evidence=new LinkedHashMap<>();evidence.put("samples",samples);evidence.put("p95_ms",p95);evidence.put("sla_ms",2000);
        Reporter.getCurrentTestResult().setAttribute("evidence",evidence);
        for(Map<String,Object> x:samples)softAssert.assertEquals(((Number)x.get("http_status")).intValue(),200,Severity.HIGH,"Successful latency sample");
        softAssert.assertTrue(p95<=2000,Severity.MEDIUM,"End-to-end p95 <= 2000 ms per sheet");softAssert.assertAll();
    }
    private Map<String,Object> latencySample(){Response r=page.verify(request);Map<String,Object> e=new LinkedHashMap<>();e.put("http_status",r.statusCode());e.put("elapsed_ms",r.time());try{JsonObject j=JsonParser.parseString(r.asString()).getAsJsonObject();e.put("response",j);}catch(Exception ignored){}return e;}
}
