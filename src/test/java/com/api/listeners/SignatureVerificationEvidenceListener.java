package com.api.listeners;

import java.nio.file.*;
import java.util.*;
import org.testng.*;
import com.google.gson.GsonBuilder;

/** Local evidence only. Deliberately does not email or publish dashboard events. */
public class SignatureVerificationEvidenceListener implements ITestListener {
    private final List<Map<String,Object>> results = Collections.synchronizedList(new ArrayList<>());
    private void record(ITestResult r, String status) {
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("case", r.getAttribute("spreadsheet_case") != null ? r.getAttribute("spreadsheet_case") : r.getName());
        if (r.getAttribute("case_status") != null) status = r.getAttribute("case_status").toString();
        if (r.getParameters().length > 0) row.put("variant", r.getParameters()[0]);
        row.put("status",status); row.put("duration_ms",r.getEndMillis()-r.getStartMillis());
        row.put("evidence",r.getAttribute("evidence"));
        if(r.getThrowable()!=null) row.put("finding",r.getThrowable().getMessage());
        results.add(row);
    }
    public void onTestSuccess(ITestResult r){record(r,"Pass");}
    public void onTestFailure(ITestResult r){record(r,"Fail");}
    public void onTestSkipped(ITestResult r){record(r,"Not Executed");}
    public void onFinish(ITestContext context){
        try {
            boolean imageVariants = Arrays.stream(context.getAllTestMethods()).anyMatch(m -> m.getRealClass().getSimpleName().equals("VerifySignatureTest_OCR"));
            Path path=Paths.get(System.getProperty("signature.evidence.path", imageVariants ? "target/signature-verification-variations/results.json" : "target/signature-verification-evidence/results.json"));
            Files.createDirectories(path.getParent());
            if (Files.exists(path)) Files.copy(path, path.resolveSibling("results-" + System.currentTimeMillis() + ".json"));
            Map<String,Object> report=new LinkedHashMap<>();
            report.put("executed_at",java.time.OffsetDateTime.now().toString());
            report.put("endpoint","https://ocr-uat.meon.co.in/api/v1/signature/verify");
            report.put("results",results);
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }catch(Exception e){throw new IllegalStateException("Unable to save sanitized evidence",e);}
    }
}
