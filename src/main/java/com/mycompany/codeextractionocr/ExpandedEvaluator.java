package com.mycompany.codeextractionocr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ExpandedEvaluator {

    private static final String[] FRAMES = {
        "frame_0", "frame_4", "frame_8", "frame_12"
    };

    private static final Method[] METHODS = {
        new Method("Tesseract raw", "_no_preprocessing.txt"),
        new Method("Tesseract cleaned", "_no_preprocessing_cleaned.txt"),
        new Method("EasyOCR raw", "_easyocr.txt")
    };

    private ExpandedEvaluator() {
    }

    public static void main(String[] args) throws IOException {
        Path base = Path.of(System.getProperty(
                "ocr.base", "C:\\ocr-test"));
        Path resultsFolder = base.resolve("results");
        List<String> csv = new ArrayList<>();
        csv.add("Frame,Method,CER (%),WER (%),Character Accuracy (%),"
                + "Syntax Valid,Validation Issues");

        for (String frame : FRAMES) {
            String truth = read(base.resolve(frame + "_ground_truth.txt"));
            for (Method method : METHODS) {
                Path output = resultsFolder.resolve(frame + method.suffix());
                if (!Files.exists(output)) {
                    System.out.println("Skipping missing file: " + output);
                    continue;
                }
                String hypothesis = read(output);
                double cer = errorRate(truth, hypothesis, false);
                double wer = errorRate(truth, hypothesis, true);
                SyntaxValidator.ValidationResult validation =
                        SyntaxValidator.validate(hypothesis);
                String issues = String.join("; ", validation.issues());

                csv.add(String.format(
                        Locale.UK,
                        "%s,%s,%.2f,%.2f,%.2f,%s,\"%s\"",
                        frame,
                        method.name(),
                        cer * 100,
                        wer * 100,
                        Math.max(0, (1 - cer) * 100),
                        validation.valid(),
                        issues.replace("\"", "\"\"")
                ));
            }
        }

        Path output = resultsFolder.resolve("expanded_evaluation.csv");
        Files.write(output, csv, StandardCharsets.UTF_8);
        System.out.println("Expanded evaluation saved to: " + output);
    }

    private static String read(Path path) throws IOException {
        return Files.readString(path, StandardCharsets.UTF_8)
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .strip();
    }

    private static double errorRate(
            String truth,
            String hypothesis,
            boolean words) {

        String[] expected = words
                ? truth.split("\\s+")
                : truth.codePoints().mapToObj(Character::toString)
                        .toArray(String[]::new);
        String[] actual = words
                ? hypothesis.split("\\s+")
                : hypothesis.codePoints().mapToObj(Character::toString)
                        .toArray(String[]::new);

        if (expected.length == 0) {
            return actual.length == 0 ? 0 : 1;
        }
        return (double) levenshtein(expected, actual) / expected.length;
    }

    private static int levenshtein(String[] first, String[] second) {
        int[] previous = new int[second.length + 1];
        int[] current = new int[second.length + 1];
        for (int j = 0; j <= second.length; j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= first.length; i++) {
            current[0] = i;
            for (int j = 1; j <= second.length; j++) {
                int cost = first[i - 1].equals(second[j - 1]) ? 0 : 1;
                current[j] = Math.min(
                        Math.min(previous[j] + 1, current[j - 1] + 1),
                        previous[j - 1] + cost
                );
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[second.length];
    }

    private record Method(String name, String suffix) {
    }
}
