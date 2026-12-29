package com.mycompany.codeextractionocr;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;


public final class TechnicalPipeline {

    private TechnicalPipeline() {
    }

    public static void main(String[] args) {
        try {
            Path base = Path.of(System.getProperty(
                    "ocr.base", "C:\\ocr-test"));
            Path frames = base.resolve("frames");
            Path selected = base.resolve("selected_frames");
            Path results = base.resolve("results");

            CodeRegion region = regionFromProperties();
            double duplicateThreshold = Double.parseDouble(
                    System.getProperty("ocr.duplicateThreshold", "0.012"));

            StableFrameSelector.SelectionSummary summary =
                    StableFrameSelector.select(
                            frames, selected, region, duplicateThreshold);

            System.out.printf(
                    "Selected %d of %d frames; removed %d duplicates.%n",
                    summary.selectedFrames().size(),
                    summary.inputFrames(),
                    summary.duplicateFrames()
            );

            ITesseract tesseract = new Tesseract();
            tesseract.setDatapath(System.getProperty(
                    "ocr.tessdata",
                    "C:\\Program Files\\Tesseract-OCR\\tessdata"));
            tesseract.setLanguage("eng");
            tesseract.setPageSegMode(6);

            Files.createDirectories(results);
            List<String> snapshots = new ArrayList<>();

            List<Path> selectedFrames = summary.selectedFrames().stream()
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();

            for (Path frame : selectedFrames) {
                String raw = tesseract.doOCR(frame.toFile());
                String cleaned = CodePostProcessor.process(raw);
                snapshots.add(cleaned);
                String name = frame.getFileName().toString()
                        .replace(".png", "_selected_cleaned.txt");
                Files.writeString(
                        results.resolve(name),
                        cleaned,
                        StandardCharsets.UTF_8
                );
            }

            String merged = CodeMerger.merge(snapshots);
            Path mergedOutput = results.resolve("reconstructed_code.txt");
            Files.writeString(
                    mergedOutput, merged, StandardCharsets.UTF_8);

            SyntaxValidator.ValidationResult validation =
                    SyntaxValidator.validate(merged);
            List<String> report = new ArrayList<>();
            report.add("Input frames: " + summary.inputFrames());
            report.add("Selected frames: "
                    + summary.selectedFrames().size());
            report.add("Duplicate frames removed: "
                    + summary.duplicateFrames());
            report.add("Syntax checks passed: " + validation.valid());
            report.addAll(validation.issues());
            Files.write(
                    results.resolve("pipeline_validation.txt"),
                    report,
                    StandardCharsets.UTF_8
            );

            System.out.println("Reconstructed code: " + mergedOutput);
            System.out.println("Syntax checks passed: "
                    + validation.valid());
            validation.issues().forEach(issue ->
                    System.out.println("- " + issue));
        } catch (Exception exception) {
            System.err.println("Technical pipeline failed:");
            exception.printStackTrace();
        }
    }

    private static CodeRegion regionFromProperties() {
        return new CodeRegion(
                Double.parseDouble(System.getProperty("ocr.crop.x", "0")),
                Double.parseDouble(System.getProperty("ocr.crop.y", "0")),
                Double.parseDouble(System.getProperty("ocr.crop.width", "1")),
                Double.parseDouble(System.getProperty("ocr.crop.height", "1"))
        );
    }
}
