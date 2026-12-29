package com.api.utility;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javax.imageio.ImageIO;

import org.testng.ITestResult;

/** Creates a self-contained visual result artifact for every TestNG invocation. */
public final class TestEvidenceScreenshot {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private TestEvidenceScreenshot() { }

    public static File capture(ITestResult result, String status) {
        String className = result.getTestClass().getRealClass().getSimpleName();
        String method = result.getMethod().getMethodName();
        String safe = (className + "_" + method + "_" + status + "_" + NAME.format(LocalDateTime.now()))
                .replaceAll("[^A-Za-z0-9._-]", "_");
        String report = ExtentReporterUtility.getReportPath();
        Path parent = report == null ? Paths.get("logs", "evidence") : Paths.get(report).toAbsolutePath().getParent();
        Path directory = parent.resolve("evidence");
        try {
            Files.createDirectories(directory);
            File output = directory.resolve(safe + ".png").toFile();
            BufferedImage image = new BufferedImage(1200, 520, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.WHITE); g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.setColor(status.equalsIgnoreCase("PASSED") ? new Color(22, 125, 72)
                    : status.equalsIgnoreCase("FAILED") ? new Color(180, 35, 35) : new Color(170, 115, 20));
            g.fillRect(0, 0, image.getWidth(), 96);
            g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 32));
            g.drawString("TEST " + status, 36, 60);
            g.setColor(new Color(35, 35, 35)); g.setFont(new Font("SansSerif", Font.PLAIN, 23));
            int y = 145;
            y = line(g, "Class: " + className, y);
            y = line(g, "Method: " + method, y);
            y = line(g, "Description: " + safeText(result.getMethod().getDescription()), y);
            y = line(g, "Duration: " + Math.max(0, result.getEndMillis() - result.getStartMillis()) + " ms", y);
            Throwable t = result.getThrowable();
            if (t != null) {
                y = line(g, "Exception: " + safeText(t.getClass().getSimpleName() + " - " + t.getMessage()), y);
            }
            g.setColor(new Color(100, 100, 100)); g.setFont(new Font("SansSerif", Font.ITALIC, 17));
            g.drawString("Generated evidence for the TestNG result; no sensitive parameter values are included.", 36, 470);
            g.dispose();
            ImageIO.write(image, "png", output);
            return output;
        } catch (Exception e) {
            return null;
        }
    }

    private static int line(Graphics2D g, String value, int y) {
        g.drawString(value == null ? "" : value, 36, y);
        return y + 58;
    }

    private static String safeText(String value) {
        if (value == null || value.trim().isEmpty()) return "-";
        String compact = value.replaceAll("\\s+", " ");
        return compact.length() > 120 ? compact.substring(0, 117) + "..." : compact;
    }
}
