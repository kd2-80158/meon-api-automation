package com.api.dataprovider;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.testng.annotations.DataProvider;
import com.api.utility.SignatureImageVariations;
import com.google.gson.*;

/** Explicit expected outcomes are input data; API scores never determine test labels. */
public class SignatureVerificationImageDataProvider {
    @DataProvider(name="signatureVerificationImages", parallel=false)
    public static Object[][] signatureVerificationImages() throws IOException {
        Path configuredRoot = configuredRoot();
        JsonObject manifest;
        try(Reader reader = configuredRoot != null
                ? Files.newBufferedReader(configuredRoot.resolve("scenarios.json"), StandardCharsets.UTF_8)
                : classpathReader("/testdata/signatureVerification/scenarios.json")) {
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
        return cases.toArray(new Object[0][]);
    }

    /**
     * Cloud runners do not guarantee that the process working directory is the
     * repository root. Prefer an explicitly supplied fixture directory only
     * when it exists; otherwise load fixtures from Maven's test classpath.
     */
    private static Path configuredRoot() {
        String configured = System.getProperty("signature.samples.dir");
        if (configured == null || configured.trim().isEmpty()) return null;
        Path root = Paths.get(configured).toAbsolutePath().normalize();
        return Files.isDirectory(root) && Files.isRegularFile(root.resolve("scenarios.json")) ? root : null;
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
