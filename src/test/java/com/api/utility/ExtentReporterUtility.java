
package com.api.utility;

import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.markuputils.MarkupHelper;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;

public final class ExtentReporterUtility {

    private static final String DEFAULT_PATH =
            "logs/report.html";

    private static final DateTimeFormatter RUN_FOLDER_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy_HH:mma", Locale.ROOT);

    private static final int MAX_LOG_LENGTH = 30000;
    private static final long MAX_INLINE_IMAGE_BYTES = 8L * 1024 * 1024;

    private static final ThreadLocal<ExtentTest> currentTest =
            new ThreadLocal<>();

    private static final ThreadLocal<Instant> startTime =
            new ThreadLocal<>();

    private static final Map<String, ExtentTest> createdTests =
            new ConcurrentHashMap<>();

    private static volatile ExtentReports extent;
    private static volatile String reportPath;

    private ExtentReporterUtility() {
    }

    /** Creates a non-overwriting report path for one TestNG class execution. */
    public static String timestampedReportPath(String className) {
        String safeClass = className == null || className.trim().isEmpty()
                ? "TestExecution"
                : className.replaceAll("[^A-Za-z0-9._-]", "_");
        String timestamp = LocalDateTime.now(ZoneId.systemDefault()).format(RUN_FOLDER_FORMAT);
        return "logs/reports/" + safeClass + "/" + timestamp + "/report.html";
    }

    // ==========================================
    // REPORT INITIALIZATION
    // ==========================================

    public static synchronized void setupSparkReporter(
            String path) {

        if (extent != null) {
            extent.flush();
            createdTests.clear();
            currentTest.remove();
            startTime.remove();
        }

        String targetPath =
                path == null || path.trim().isEmpty()
                        ? DEFAULT_PATH
                        : path;

        File reportFile = new File(targetPath);
        File parent = reportFile.getAbsoluteFile()
                                .getParentFile();

        if (parent != null && !parent.exists()
                && !parent.mkdirs()) {
            throw new IllegalStateException(
                    "Cannot create report directory: "
                            + parent);
        }

        ExtentSparkReporter spark =
                new ExtentSparkReporter(targetPath);

        spark.config().setDocumentTitle(
                "API Automation Test Results");

        spark.config().setReportName(
                "API Automation Execution Report");

        spark.config().setTheme(Theme.DARK);

        spark.config().setTimeStampFormat(
                "dd-MM-yyyy HH:mm:ss");

        ExtentReports reports = new ExtentReports();

        reports.attachReporter(spark);

        reports.setSystemInfo(
                "Automation Framework",
                "Java | TestNG | Rest Assured");

        reports.setSystemInfo(
                "Environment",
                System.getProperty("env", "QA"));

        reports.setSystemInfo(
                "Operating System",
                System.getProperty("os.name", "Unknown"));

        reports.setSystemInfo(
                "Java Version",
                System.getProperty("java.version", "Unknown"));

        reports.setSystemInfo(
                "Execution Mode",
                System.getProperty("executionMode", "Local"));

        reportPath = targetPath;
        extent = reports;
    }

    // ==========================================
    // TEST CREATION
    // ==========================================

    public static ExtentTest createExtentTest(
            String uniqueId,
            String displayName) {

        Objects.requireNonNull(
                uniqueId, "uniqueId must not be null");

        if (extent == null) {
            setupSparkReporter(DEFAULT_PATH);
        }

        synchronized (createdTests) {

            ExtentTest test = createdTests.get(uniqueId);

            if (test == null) {

                test = extent.createTest(
                        displayName == null
                                ? uniqueId
                                : displayName);

                createdTests.put(uniqueId, test);
            }

            currentTest.set(test);
            startTime.set(Instant.now());

            return test;
        }
    }

    public static ExtentTest createExtentTest(
            String displayName) {

        String uid = displayName == null
                ? "unnamed-test"
                : displayName;

        return createExtentTest(uid, displayName);
    }

    /**
     * Creates a separate entry for an invocation.
     *
     * Use a stable invocation identifier for
     * DataProvider-driven and repeated tests.
     */
    public static ExtentTest createInvocationTest(
            String methodId,
            String invocationId,
            String displayName) {

        return createExtentTest(
                methodId + "#" + invocationId,
                displayName);
    }

    public static ExtentTest getTest() {
        return currentTest.get();
    }

    // ==========================================
    // COMMON LOGGING
    // ==========================================

    private static void log(
            Status status,
            String message) {

        ExtentTest test = currentTest.get();

        if (test != null) {
            test.log(status,
                    message == null ? "" : message);
        }
    }

    public static void info(String message) {
        log(Status.INFO, message);
    }

    public static void pass(String message) {
        log(Status.PASS, message);
    }

    public static void fail(String message) {
        log(Status.FAIL, message);
    }

    public static void skip(String message) {
        log(Status.SKIP, message);
    }

    public static void warning(String message) {
        log(Status.WARNING, message);
    }

    public static void fail(Throwable throwable) {

        ExtentTest test = getTest();

        if (test != null && throwable != null) {
            test.fail(throwable);
        }
    }

    // ==========================================
    // TEST CATEGORIZATION
    // ==========================================

    public static void assignCategory(
            String... categories) {

        ExtentTest test = getTest();

        if (test != null
                && categories != null
                && categories.length > 0) {

            test.assignCategory(categories);
        }
    }

    public static void assignAuthor(String author) {

        ExtentTest test = getTest();

        if (test != null && author != null) {
            test.assignAuthor(author);
        }
    }

    // ==========================================
    // STRUCTURED JSON REPORTING
    // ==========================================

    public static void logJson(
            String title,
            String json) {

        ExtentTest test = getTest();

        if (test == null) {
            return;
        }

        test.info(title == null ? "JSON" : title);

        if (json == null) {
            test.info("No JSON content");
            return;
        }

        String formatted = json;

        try {
            formatted = new GsonBuilder()
                    .setPrettyPrinting()
                    .create()
                    .toJson(
                            new JsonParser().parse(json));
        } catch (Exception ignored) {
            // Log non-JSON content as plain text.
        }

        if (formatted.length() > MAX_LOG_LENGTH) {
            formatted = formatted.substring(
                    0, MAX_LOG_LENGTH)
                    + "\n... [Content truncated]";
        }

        test.info(
                MarkupHelper.createCodeBlock(formatted));
    }

    // ==========================================
    // API REQUEST / RESPONSE REPORTING
    // ==========================================

    public static void logApiRequest(
            String method,
            String url,
            String requestBody) {

        info("HTTP Method: " + method);
        info("Request URL: " + url);

        if (requestBody != null
                && !requestBody.isEmpty()) {

            logJson("Request Payload", requestBody);
        }
    }

    public static void logApiResponse(
            int statusCode,
            long responseTimeMs,
            String responseBody) {

        info("HTTP Status Code: " + statusCode);

        info("API Response Time: "
                + responseTimeMs + " ms");

        if (responseBody != null
                && !responseBody.isEmpty()) {

            logJson("Response Body", responseBody);
        }
    }

    // ==========================================
    // EXPECTED VS ACTUAL VALIDATION
    // ==========================================

    public static void logComparison(
            String field,
            Object expected,
            Object actual,
            boolean matched) {

        String message =
                "Field: " + field
                        + " | Expected: " + expected
                        + " | Actual: " + actual;

        if (matched) {
            pass(message);
        } else {
            fail(message);
        }
    }

    // ==========================================
    // EXECUTION DURATION
    // ==========================================

    public static void logExecutionTime() {

        Instant start = startTime.get();

        if (start != null) {

            long duration = Duration.between(
                    start, Instant.now()).toMillis();

            info("Test Execution Time: "
                    + duration + " ms");
        }
    }

    // ==========================================
    // SCREENSHOT ATTACHMENT
    // ==========================================

    public static void addImageToReport(
            String title,
            String imagePath) {

        addImageToReport(getTest(), title, imagePath);
    }

    /** Embed an input image so an emailed HTML report remains self-contained. */
    public static void addImageToReport(
            ExtentTest test,
            String title,
            String imagePath) {

        if (test == null) {
            return;
        }

        try {

            if (imagePath == null
                    || imagePath.trim().isEmpty()) {

                test.warning(
                        "Screenshot path is empty");
                return;
            }

            File file = new File(imagePath);

            if (!file.isFile()) {

                test.warning(
                        "Screenshot not found: "
                                + imagePath);
                return;
            }

            String name = file.getName().toLowerCase(Locale.ROOT);
            String mimeType;
            if (name.endsWith(".png")) {
                mimeType = "image/png";
            } else if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
                mimeType = "image/jpeg";
            } else if (name.endsWith(".gif")) {
                mimeType = "image/gif";
            } else if (name.endsWith(".webp")) {
                mimeType = "image/webp";
            } else {
                test.info("Input file: " + file.getName() + " (preview unavailable)");
                return;
            }

            if (file.length() == 0 || file.length() > MAX_INLINE_IMAGE_BYTES) {
                test.warning("Image preview unavailable for " + file.getName()
                        + " (empty or larger than 8 MB)");
                return;
            }

            String dataUrl = "data:" + mimeType + ";base64,"
                    + Base64.getEncoder().encodeToString(Files.readAllBytes(file.toPath()));
            test.addScreenCaptureFromBase64String(dataUrl, title);

        } catch (Exception e) {

            test.warning(
                    "Unable to attach image: "
                            + e.getMessage());
        }
    }

    // ==========================================
    // REPORT MANAGEMENT
    // ==========================================

    public static synchronized void flushReport() {

        if (extent != null) {
            extent.flush();
        }
    }

    public static void clearCurrentTest() {

        currentTest.remove();
        startTime.remove();
    }

    public static String getReportPath() {
        return reportPath;
    }

    public static String getSimpleSummary(
            String suiteName,
            int total,
            int passed,
            int failed,
            int skipped) {

        return String.format(
                "%s - Tests: total=%d, passed=%d, "
                        + "failed=%d, skipped=%d",
                suiteName == null ? "Tests" : suiteName,
                total, passed, failed, skipped);
    }
}
