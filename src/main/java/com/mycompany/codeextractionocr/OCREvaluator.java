package com.mycompany.codeextractionocr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OCREvaluator {

    private static final String BASE_FOLDER =
            "C:\\ocr-test";

    private static final String RESULTS_FOLDER =
            BASE_FOLDER + "\\results";

    private static final String CSV_OUTPUT =
            RESULTS_FOLDER + "\\evaluation_results.csv";

    private static final String[] FRAMES = {
        "frame_0",
        "frame_4",
        "frame_8",
        "frame_12"
    };

    private static final MethodConfig[] METHODS = {
    new MethodConfig(
            "No Preprocessing - Raw",
            "_no_preprocessing.txt"
    ),
    new MethodConfig(
            "No Preprocessing - Cleaned",
            "_no_preprocessing_cleaned.txt"
    ),
    new MethodConfig(
            "Resize - Raw",
            "_resize.txt"
    ),
    new MethodConfig(
            "Resize - Cleaned",
            "_resize_cleaned.txt"
    ),
    new MethodConfig(
            "Threshold - Raw",
            "_threshold.txt"
    ),
    new MethodConfig(
            "Threshold - Cleaned",
            "_threshold_cleaned.txt"
    ),
    new MethodConfig(
        "EasyOCR - Raw",
        "_easyocr.txt"
    )
};

    public static void main(String[] args) {

        List<EvaluationResult> results =
                new ArrayList<>();

        Map<String, List<Double>> cerByMethod =
                new LinkedHashMap<>();

        Map<String, List<Double>> accuracyByMethod =
                new LinkedHashMap<>();

        for (MethodConfig method : METHODS) {

            cerByMethod.put(
                    method.displayName,
                    new ArrayList<>()
            );

            accuracyByMethod.put(
                    method.displayName,
                    new ArrayList<>()
            );
        }

        System.out.println(
                "=========================================================================="
        );

        System.out.printf(
                "%-10s %-20s %10s %12s %12s%n",
                "Frame",
                "Method",
                "Distance",
                "CER (%)",
                "Accuracy (%)"
        );

        System.out.println(
                "=========================================================================="
        );

        for (String frame : FRAMES) {

            Path groundTruthPath =
                    Paths.get(
                            BASE_FOLDER,
                            frame + "_ground_truth.txt"
                    );

            if (!Files.exists(groundTruthPath)) {

                System.out.println(
                        "Missing ground-truth file: "
                        + groundTruthPath
                );

                continue;
            }

            try {

                String groundTruth =
                        Files.readString(
                                groundTruthPath,
                                StandardCharsets.UTF_8
                        );

                groundTruth =
                        normaliseLineEndings(
                                groundTruth
                        );

                for (MethodConfig method : METHODS) {

                    Path ocrPath =
                            Paths.get(
                                    RESULTS_FOLDER,
                                    frame
                                    + method.fileSuffix
                            );

                    if (!Files.exists(ocrPath)) {

                        System.out.println(
                                "Missing OCR file: "
                                + ocrPath
                        );

                        continue;
                    }

                    String ocrText =
                            Files.readString(
                                    ocrPath,
                                    StandardCharsets.UTF_8
                            );

                    ocrText =
                            normaliseLineEndings(
                                    ocrText
                            );

                    EvaluationResult result =
                            evaluate(
                                    frame,
                                    method.displayName,
                                    groundTruth,
                                    ocrText
                            );

                    results.add(result);

                    cerByMethod
                            .get(method.displayName)
                            .add(result.cer);

                    accuracyByMethod
                            .get(method.displayName)
                            .add(result.accuracy);

                    System.out.printf(
                            "%-10s %-20s %10d %12.2f %12.2f%n",
                            result.frame,
                            result.method,
                            result.distance,
                            result.cer * 100.0,
                            result.accuracy
                    );
                }

                System.out.println();

            } catch (IOException e) {

                System.out.println(
                        "Error reading files for "
                        + frame
                );

                e.printStackTrace();
            }
        }

        printAverageResults(
                cerByMethod,
                accuracyByMethod
        );

        try {

            saveResultsToCsv(
                    results,
                    cerByMethod,
                    accuracyByMethod
            );

            System.out.println(
                    "\nCSV saved to:"
            );

            System.out.println(
                    CSV_OUTPUT
            );

        } catch (IOException e) {

            System.out.println(
                    "Could not save the CSV file."
            );

            e.printStackTrace();
        }
    }

    private static EvaluationResult evaluate(
            String frame,
            String method,
            String groundTruth,
            String ocrText) {

        int distance =
                levenshteinDistance(
                        groundTruth,
                        ocrText
                );

        int groundTruthLength =
                groundTruth.length();

        double cer;

        if (groundTruthLength == 0) {

            cer = ocrText.isEmpty()
                    ? 0.0
                    : 1.0;

        } else {

            cer =
                    (double) distance
                    / groundTruthLength;
        }

        double accuracy =
                Math.max(
                        0.0,
                        (1.0 - cer) * 100.0
                );

        return new EvaluationResult(
                frame,
                method,
                groundTruthLength,
                ocrText.length(),
                distance,
                cer,
                accuracy
        );
    }

    private static void printAverageResults(
            Map<String, List<Double>> cerByMethod,
            Map<String, List<Double>> accuracyByMethod) {

        System.out.println(
                "=========================================================================="
        );

        System.out.println(
                "AVERAGE RESULTS"
        );

        System.out.println(
                "=========================================================================="
        );

        System.out.printf(
                "%-20s %15s %18s%n",
                "Method",
                "Average CER (%)",
                "Average Accuracy (%)"
        );

        System.out.println(
                "--------------------------------------------------------------------------"
        );

        String bestMethod = "";
        double lowestAverageCer =
                Double.MAX_VALUE;

        for (MethodConfig method : METHODS) {

            List<Double> cerValues =
                    cerByMethod.get(
                            method.displayName
                    );

            List<Double> accuracyValues =
                    accuracyByMethod.get(
                            method.displayName
                    );

            if (cerValues.isEmpty()) {

                continue;
            }

            double averageCer =
                    calculateAverage(
                            cerValues
                    );

            double averageAccuracy =
                    calculateAverage(
                            accuracyValues
                    );

            System.out.printf(
                    "%-20s %15.2f %18.2f%n",
                    method.displayName,
                    averageCer * 100.0,
                    averageAccuracy
            );

            if (averageCer
                    < lowestAverageCer) {

                lowestAverageCer =
                        averageCer;

                bestMethod =
                        method.displayName;
            }
        }

        if (!bestMethod.isEmpty()) {

            System.out.println(
                    "\nBest-performing method: "
                    + bestMethod
            );

            System.out.printf(
                    "Lowest average CER: %.2f%%%n",
                    lowestAverageCer * 100.0
            );
        }
    }

    private static void saveResultsToCsv(
            List<EvaluationResult> results,
            Map<String, List<Double>> cerByMethod,
            Map<String, List<Double>> accuracyByMethod)
            throws IOException {

        StringBuilder csv =
                new StringBuilder();

        csv.append(
                "Frame,Method,Ground Truth Characters,"
                + "OCR Characters,Levenshtein Distance,"
                + "CER,Character Accuracy (%)\n"
        );

        for (EvaluationResult result : results) {

            csv.append(
                    escapeCsv(result.frame)
            ).append(",");

            csv.append(
                    escapeCsv(result.method)
            ).append(",");

            csv.append(
                    result.groundTruthLength
            ).append(",");

            csv.append(
                    result.ocrLength
            ).append(",");

            csv.append(
                    result.distance
            ).append(",");

            csv.append(
                    String.format(
                            java.util.Locale.UK,
                            "%.4f",
                            result.cer
                    )
            ).append(",");

            csv.append(
                    String.format(
                            java.util.Locale.UK,
                            "%.2f",
                            result.accuracy
                    )
            ).append("\n");
        }

        csv.append("\n");
        csv.append(
                "Average Results\n"
        );

        csv.append(
                "Method,Average CER,"
                + "Average CER (%),"
                + "Average Accuracy (%)\n"
        );

        for (MethodConfig method : METHODS) {

            List<Double> cerValues =
                    cerByMethod.get(
                            method.displayName
                    );

            List<Double> accuracyValues =
                    accuracyByMethod.get(
                            method.displayName
                    );

            if (cerValues.isEmpty()) {

                continue;
            }

            double averageCer =
                    calculateAverage(
                            cerValues
                    );

            double averageAccuracy =
                    calculateAverage(
                            accuracyValues
                    );

            csv.append(
                    escapeCsv(
                            method.displayName
                    )
            ).append(",");

            csv.append(
                    String.format(
                            java.util.Locale.UK,
                            "%.4f",
                            averageCer
                    )
            ).append(",");

            csv.append(
                    String.format(
                            java.util.Locale.UK,
                            "%.2f",
                            averageCer * 100.0
                    )
            ).append(",");

            csv.append(
                    String.format(
                            java.util.Locale.UK,
                            "%.2f",
                            averageAccuracy
                    )
            ).append("\n");
        }

        Files.createDirectories(
                Paths.get(
                        RESULTS_FOLDER
                )
        );

        Files.writeString(
                Paths.get(CSV_OUTPUT),
                csv.toString(),
                StandardCharsets.UTF_8
        );
    }

    private static double calculateAverage(
            List<Double> values) {

        if (values.isEmpty()) {

            return 0.0;
        }

        double total = 0.0;

        for (double value : values) {

            total += value;
        }

        return total / values.size();
    }

    private static String normaliseLineEndings(
            String text) {

        return text
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .strip();
    }

    public static int levenshteinDistance(
            String source,
            String target) {

        int[] previousRow =
                new int[target.length() + 1];

        int[] currentRow =
                new int[target.length() + 1];

        for (int j = 0;
                j <= target.length();
                j++) {

            previousRow[j] = j;
        }

        for (int i = 1;
                i <= source.length();
                i++) {

            currentRow[0] = i;

            for (int j = 1;
                    j <= target.length();
                    j++) {

                int substitutionCost =
                        source.charAt(i - 1)
                        == target.charAt(j - 1)
                        ? 0
                        : 1;

                int deletion =
                        previousRow[j] + 1;

                int insertion =
                        currentRow[j - 1] + 1;

                int substitution =
                        previousRow[j - 1]
                        + substitutionCost;

                currentRow[j] =
                        Math.min(
                                Math.min(
                                        deletion,
                                        insertion
                                ),
                                substitution
                        );
            }

            int[] temporary =
                    previousRow;

            previousRow =
                    currentRow;

            currentRow =
                    temporary;
        }

        return previousRow[target.length()];
    }

    private static String escapeCsv(
            String value) {

        if (value.contains(",")
                || value.contains("\"")
                || value.contains("\n")) {

            return "\""
                    + value.replace(
                            "\"",
                            "\"\""
                    )
                    + "\"";
        }

        return value;
    }

    private static class MethodConfig {

        private final String displayName;
        private final String fileSuffix;

        MethodConfig(
                String displayName,
                String fileSuffix) {

            this.displayName =
                    displayName;

            this.fileSuffix =
                    fileSuffix;
        }
    }

    private static class EvaluationResult {

        private final String frame;
        private final String method;
        private final int groundTruthLength;
        private final int ocrLength;
        private final int distance;
        private final double cer;
        private final double accuracy;

        EvaluationResult(
                String frame,
                String method,
                int groundTruthLength,
                int ocrLength,
                int distance,
                double cer,
                double accuracy) {

            this.frame =
                    frame;

            this.method =
                    method;

            this.groundTruthLength =
                    groundTruthLength;

            this.ocrLength =
                    ocrLength;

            this.distance =
                    distance;

            this.cer =
                    cer;

            this.accuracy =
                    accuracy;
        }
    }
}