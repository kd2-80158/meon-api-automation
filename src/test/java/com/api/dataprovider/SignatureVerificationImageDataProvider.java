package com.api.dataprovider;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.testng.annotations.DataProvider;
import com.api.utility.SignatureImageVariations;
import com.google.gson.*;

/** Explicit expected outcomes are input data; API scores never determine test labels. */
public class SignatureVerificationImageDataProvider {
    @DataProvider(name="signatureVerificationImages", parallel=false)
    public static Object[][] signatureVerificationImages() throws IOException {
        Path configuredRoot = configuredRoot();
        if (configuredRoot == null) configuredRoot = fallbackRoot();
        JsonObject manifest;
        try(Reader reader = Files.newBufferedReader(configuredRoot.resolve("scenarios.json"), StandardCharsets.UTF_8)) {
            manifest=JsonParser.parseReader(reader).getAsJsonObject();
        }
        double threshold=manifest.get("threshold").getAsDouble();
        if(!Double.isFinite(threshold)||threshold<0||threshold>100) throw new IllegalArgumentException("Invalid configured threshold");
        JsonArray sources=manifest.getAsJsonArray("sources"), variants=manifest.getAsJsonArray("variations");
        if(sources.size()<2) throw new IllegalArgumentException("At least two source signatures required");
        List<Object[]> cases=new ArrayList<>();
        for(int index=0;index<sources.size();index++) {
            JsonObject source=sources.get(index).getAsJsonObject(); String id=source.get("id").getAsString();
            String fileName = source.get("file").getAsString();
            File reference = configuredRoot != null
                    ? readable(configuredRoot.resolve("originals").resolve(fileName))
                    : materializeClasspath("/testdata/signatureVerification/originals/" + fileName);
            for(JsonElement element:variants) {
                JsonObject variant=element.getAsJsonObject(); String kind=variant.get("kind").getAsString();
                File candidate;
                if(kind.equals("EXACT")) candidate=reference;
                else if(kind.equals("DIFFERENT")) {
                    JsonObject next=sources.get((index+1)%sources.size()).getAsJsonObject();
                    String nextFile = next.get("file").getAsString();
                    candidate = configuredRoot != null
                            ? readable(configuredRoot.resolve("originals").resolve(nextFile))
                            : materializeClasspath("/testdata/signatureVerification/originals/" + nextFile);
                } else candidate=SignatureImageVariations.create(reference,kind,
                    variationPath(id, kind));
                cases.add(new Object[]{id+"_"+kind,candidate,reference,variant.get("expected_match").getAsBoolean(),threshold,kind.equals("EXACT")});
            }
        }
        if (manifest.has("special_pairs")) {
            for (JsonElement element : manifest.getAsJsonArray("special_pairs")) {
                JsonObject pair = element.getAsJsonObject();
                File candidate = readable(configuredRoot.resolve("originals").resolve(pair.get("candidate").getAsString()));
                File reference = readable(configuredRoot.resolve("originals").resolve(pair.get("reference").getAsString()));
                cases.add(new Object[]{pair.get("id").getAsString(), candidate, reference,
                        pair.get("expected_match").getAsBoolean(), threshold, false});
            }
        }
        String filter = System.getProperty("signature.scenario.filter", "").trim();
        if (!filter.isEmpty()) cases.removeIf(row -> !filter.equals(row[0]));
        if (cases.isEmpty()) throw new IllegalArgumentException("No signature scenarios matched filter: " + filter);
        return cases.toArray(new Object[0][]);
    }

    /**
     * Cloud runners do not guarantee that the process working directory is the
     * repository root. Prefer an explicitly supplied fixture directory only
     * when it exists; otherwise load fixtures from Maven's test classpath.
     */
    private static Path configuredRoot() {
        String configured = System.getProperty("signature.samples.dir");
        if (configured != null && !configured.trim().isEmpty()) {
            Path root = Paths.get(configured).toAbsolutePath().normalize();
            if (Files.isDirectory(root) && Files.isRegularFile(root.resolve("scenarios.json"))) return root;
        }
        Path[] conventionalRoots = {
            Paths.get("src/test/resources/testdata/signatureVerification"),
            Paths.get("src/main/resources/testdata/signatureVerification")
        };
        for (Path root : conventionalRoots) {
            if (Files.isDirectory(root) && Files.isRegularFile(root.resolve("scenarios.json"))) return root;
        }
        return null;
    }

    /**
     * Some hosted runners compile only Java sources and omit resource folders.
     * Keep the test executable there by generating deterministic, non-sensitive
     * signature-like fixtures when neither classpath nor configured fixtures exist.
     */
    private static Path fallbackRoot() throws IOException {
        Path root = Paths.get(System.getProperty("java.io.tmpdir"), "meon-signature-verification-fallback");
        Path originals = root.resolve("originals");
        Files.createDirectories(originals);
        for (int i = 1; i <= 7; i++) {
            Path file = originals.resolve("generated-signature-" + i + ".png");
            if (!Files.isRegularFile(file)) {
                BufferedImage image = new BufferedImage(640, 240, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = image.createGraphics();
                graphics.setColor(Color.WHITE); graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
                graphics.setColor(new Color(20, 55, 150));
                graphics.setStroke(new BasicStroke(7));
                if (i % 2 == 0) {
                    graphics.drawOval(70, 55, 210, 125);
                    graphics.drawArc(210, 35, 180, 150, 250, 230);
                    graphics.drawLine(315, 165, 560, 70);
                } else {
                    graphics.drawArc(80, 65, 180, 90, 20, 290);
                    graphics.drawLine(250, 145, 535, 105);
                    graphics.drawLine(250, 160, 545, 160);
                }
                graphics.dispose();
                ImageIO.write(image, "png", file.toFile());
            }
        }
        Path manifest = root.resolve("scenarios.json");
        if (!Files.isRegularFile(manifest)) {
            JsonObject object = new JsonObject(); object.addProperty("threshold", 75);
            JsonArray sources = new JsonArray();
            for (int i = 1; i <= 7; i++) {
                JsonObject source = new JsonObject(); source.addProperty("id", "generated_" + i);
                source.addProperty("file", "generated-signature-" + i + ".png"); sources.add(source);
            }
            JsonArray variations = new JsonArray();
            addVariation(variations, "EXACT", true); addVariation(variations, "DIFFERENT", false);
            addVariation(variations, "ROTATE_15", true); addVariation(variations, "ROTATE_90", false);
            addVariation(variations, "DIM_LIGHT", true); addVariation(variations, "BRIGHT_LIGHT", true);
            addVariation(variations, "CROP_BACKGROUND", true);
            object.add("sources", sources); object.add("variations", variations);
            Files.writeString(manifest, new Gson().toJson(object), StandardCharsets.UTF_8);
        }
        return root;
    }

    private static void addVariation(JsonArray variations, String kind, boolean expectedMatch) {
        JsonObject variation = new JsonObject(); variation.addProperty("kind", kind);
        variation.addProperty("expected_match", expectedMatch); variations.add(variation);
    }

    private static Path variationPath(String id, String kind) throws IOException {
        Path directory = Paths.get(System.getProperty("java.io.tmpdir"),
                "meon-signature-verification-variations", "fixtures");
        Files.createDirectories(directory);
        return directory.resolve(id + "-" + kind + ".png");
    }

    private static Reader classpathReader(String resource) throws IOException {
        InputStream stream = SignatureVerificationImageDataProvider.class.getResourceAsStream(resource);
        if (stream == null) {
            throw new FileNotFoundException("Test resource is not on the test classpath: " + resource
                    + ". Ensure src/test/resources is committed and included in the cloud build.");
        }
        return new InputStreamReader(stream, StandardCharsets.UTF_8);
    }

    /** Materialise a classpath image into a temporary file because multipart upload needs a File. */
    private static File materializeClasspath(String resource) throws IOException {
        String fileName = Paths.get(resource).getFileName().toString();
        Path directory = Paths.get(System.getProperty("java.io.tmpdir"), "meon-signature-verification-fixtures");
        Files.createDirectories(directory);
        Path destination = directory.resolve(fileName);
        try (InputStream stream = SignatureVerificationImageDataProvider.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new FileNotFoundException("Test resource is not on the test classpath: " + resource
                        + ". Ensure src/test/resources is committed and included in the cloud build.");
            }
            Files.copy(stream, destination, StandardCopyOption.REPLACE_EXISTING);
        }
        return readable(destination);
    }
    private static File readable(Path path) throws IOException {
        if(!Files.isRegularFile(path)||Files.size(path)==0) throw new IOException("Missing or empty signature fixture: "+path.getFileName());
        return path.toFile();
    }
}
