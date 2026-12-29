package com.mycompany.codeextractionocr;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;


public class FullVideoEvaluator {

    public static void main(String[] args) {

        /*
         * Update these paths whenever evaluating a new reconstruction.
         */
        String groundTruthPath =
                "C:\\ocr-test\\results\\hello_tutorial_ground_truth.txt";

        String reconstructedPath =
                "C:\\Major Project\\TestingFrontend\\"
                + "video_extraction_20260819_223224\\"
                + "results\\reconstructed_source_code.txt";

        try {

            evaluate(
                    groundTruthPath,
                    reconstructedPath
            );

        } catch (Exception exception) {

            System.out.println(
                    "Full-video evaluation failed."
            );

            exception.printStackTrace();
        }
    }

    public static void evaluate(
            String groundTruthPath,
            String reconstructedPath)
            throws Exception {

        Path groundTruthFile =
                Paths.get(groundTruthPath);

        Path reconstructedFile =
                Paths.get(reconstructedPath);

        validateFile(
                groundTruthFile,
                "Ground-truth"
        );

        validateFile(
                reconstructedFile,
                "Reconstructed"
        );

        String groundTruth =
                Files.readString(
                        groundTruthFile,
                        StandardCharsets.UTF_8
                );

        String reconstructed =
                Files.readString(
                        reconstructedFile,
                        StandardCharsets.UTF_8
                );

        String exactGroundTruth =
                normaliseLineEndings(
                        groundTruth
                );

        String exactReconstructed =
                normaliseLineEndings(
                        reconstructed
                );

        EvaluationResult exactResult =
                calculateMetrics(
                        exactGroundTruth,
                        exactReconstructed
                );

        String normalisedGroundTruth =
                normaliseWhitespace(
                        groundTruth
                );

        String normalisedReconstructed =
                normaliseWhitespace(
                        reconstructed
                );

        EvaluationResult normalisedResult =
                calculateMetrics(
                        normalisedGroundTruth,
                        normalisedReconstructed
                );

        printResults(
                groundTruthFile,
                reconstructedFile,
                exactResult,
                normalisedResult
        );

        Path csvOutput =
                reconstructedFile
                        .getParent()
                        .resolve(
                                "full_video_evaluation.csv"
                        );

        saveCsv(
                csvOutput,
                exactResult,
                normalisedResult
        );

        System.out.println();

        System.out.println(
                "CSV saved to:"
        );

        System.out.println(
                csvOutput.toAbsolutePath()
        );
    }

    private static EvaluationResult calculateMetrics(
            String groundTruth,
            String reconstructed) {

        int groundTruthCharacters =
                groundTruth.length();

        int reconstructedCharacters =
                reconstructed.length();

        int distance =
                levenshtein(
                        groundTruth,
                        reconstructed
                );

        double cer;

        if (groundTruthCharacters == 0) {

            cer =
                    reconstructedCharacters == 0
                    ? 0.0
                    : 1.0;

        } else {

            cer =
                    (double) distance
                    / groundTruthCharacters;
        }

        double accuracy =
                Math.max(
                        0.0,
                        1.0 - cer
                );

        return new EvaluationResult(
                groundTruthCharacters,
                reconstructedCharacters,
                distance,
                cer,
                accuracy
        );
    }

    private static void printResults(
            Path groundTruthFile,
            Path reconstructedFile,
            EvaluationResult exact,
            EvaluationResult normalised) {

        System.out.println(
                "============================================================"
        );

        System.out.println(
                "FULL VIDEO OCR / RECONSTRUCTION EVALUATION"
        );

        System.out.println(
                "============================================================"
        );

        System.out.println(
                "Ground truth file:"
        );

        System.out.println(
                groundTruthFile.toAbsolutePath()
        );

        System.out.println();

        System.out.println(
                "Reconstructed file:"
        );

        System.out.println(
                reconstructedFile.toAbsolutePath()
        );

        System.out.println();

        System.out.println(
                "---------------- EXACT EVALUATION ----------------"
        );

        System.out.println(
                "Ground-truth characters: "
                + exact.groundTruthCharacters()
        );

        System.out.println(
                "Reconstructed characters: "
                + exact.reconstructedCharacters()
        );

        System.out.println(
                "Levenshtein distance: "
                + exact.distance()
        );

        System.out.printf(
                Locale.US,
                "Character Error Rate: %.4f%n",
                exact.cer()
        );

        System.out.printf(
                Locale.US,
                "Character Error Rate: %.2f%%%n",
                exact.cer() * 100
        );

        System.out.printf(
                Locale.US,
                "Character Accuracy: %.2f%%%n",
                exact.accuracy() * 100
        );

        System.out.println();

        System.out.println(
                "---------- WHITESPACE-NORMALISED EVALUATION ----------"
        );

        System.out.println(
                "Ground-truth characters: "
                + normalised.groundTruthCharacters()
        );

        System.out.println(
                "Reconstructed characters: "
                + normalised.reconstructedCharacters()
        );

        System.out.println(
                "Levenshtein distance: "
                + normalised.distance()
        );

        System.out.printf(
                Locale.US,
                "Character Error Rate: %.4f%n",
                normalised.cer()
        );

        System.out.printf(
                Locale.US,
                "Character Error Rate: %.2f%%%n",
                normalised.cer() * 100
        );

        System.out.printf(
                Locale.US,
                "Character Accuracy: %.2f%%%n",
                normalised.accuracy() * 100
        );

        System.out.println(
                "============================================================"
        );
    }

    private static void saveCsv(
            Path csvOutput,
            EvaluationResult exact,
            EvaluationResult normalised)
            throws Exception {

        StringBuilder csv =
                new StringBuilder();

        csv.append(
                "Evaluation Type,Metric,Value"
        );

        csv.append(
                System.lineSeparator()
        );

        appendCsvRow(
                csv,
                "Exact",
                "Ground Truth Characters",
                exact.groundTruthCharacters()
        );

        appendCsvRow(
                csv,
                "Exact",
                "Reconstructed Characters",
                exact.reconstructedCharacters()
        );

        appendCsvRow(
                csv,
                "Exact",
                "Levenshtein Distance",
                exact.distance()
        );

        appendCsvRow(
                csv,
                "Exact",
                "Character Error Rate",
                String.format(
                        Locale.US,
                        "%.6f",
                        exact.cer()
                )
        );

        appendCsvRow(
                csv,
                "Exact",
                "Character Error Rate (%)",
                String.format(
                        Locale.US,
                        "%.2f",
                        exact.cer() * 100
                )
        );

        appendCsvRow(
                csv,
                "Exact",
                "Character Accuracy (%)",
                String.format(
                        Locale.US,
                        "%.2f",
                        exact.accuracy() * 100
                )
        );

        appendCsvRow(
                csv,
                "Whitespace Normalised",
                "Ground Truth Characters",
                normalised.groundTruthCharacters()
        );

        appendCsvRow(
                csv,
                "Whitespace Normalised",
                "Reconstructed Characters",
                normalised.reconstructedCharacters()
        );

        appendCsvRow(
                csv,
                "Whitespace Normalised",
                "Levenshtein Distance",
                normalised.distance()
        );

        appendCsvRow(
                csv,
                "Whitespace Normalised",
                "Character Error Rate",
                String.format(
                        Locale.US,
                        "%.6f",
                        normalised.cer()
                )
        );

        appendCsvRow(
                csv,
                "Whitespace Normalised",
                "Character Error Rate (%)",
                String.format(
                        Locale.US,
                        "%.2f",
                        normalised.cer() * 100
                )
        );

        appendCsvRow(
                csv,
                "Whitespace Normalised",
                "Character Accuracy (%)",
                String.format(
                        Locale.US,
                        "%.2f",
                        normalised.accuracy() * 100
                )
        );

        Files.writeString(
                csvOutput,
                csv.toString(),
                StandardCharsets.UTF_8
        );
    }

    private static void appendCsvRow(
            StringBuilder csv,
            String evaluationType,
            String metric,
            Object value) {

        csv.append(evaluationType)
                .append(",")
                .append(metric)
                .append(",")
                .append(value)
                .append(System.lineSeparator());
    }

    private static void validateFile(
            Path file,
            String description) {

        if (!Files.exists(file)) {

            throw new IllegalArgumentException(
                    description
                    + " file not found: "
                    + file
            );
        }

        if (!Files.isRegularFile(file)) {

            throw new IllegalArgumentException(
                    description
                    + " path is not a file: "
                    + file
            );
        }
    }

    private static String normaliseLineEndings(
            String text) {

        return text
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .strip();
    }

    private static String normaliseWhitespace(
            String text) {

        return normaliseLineEndings(text)
                .replaceAll("\\s+", " ")
                .strip();
    }

    /**
     * Memory-efficient Levenshtein distance.
     */
    private static int levenshtein(
            String first,
            String second) {

        /*
         * Keep the second dimension as the shorter string
         * where possible to reduce memory use.
         */
        if (second.length()
                > first.length()) {

            String temporary = first;

            first = second;
            second = temporary;
        }

        int[] previous =
                new int[
                        second.length() + 1
                ];

        int[] current =
                new int[
                        second.length() + 1
                ];

        for (int column = 0;
                column <= second.length();
                column++) {

            previous[column] =
                    column;
        }

        for (int row = 1;
                row <= first.length();
                row++) {

            current[0] =
                    row;

            for (int column = 1;
                    column <= second.length();
                    column++) {

                int substitutionCost =
                        first.charAt(row - 1)
                        == second.charAt(column - 1)
                        ? 0
                        : 1;

                int deletion =
                        previous[column] + 1;

                int insertion =
                        current[column - 1] + 1;

                int substitution =
                        previous[column - 1]
                        + substitutionCost;

                current[column] =
                        Math.min(
                                Math.min(
                                        deletion,
                                        insertion
                                ),
                                substitution
                        );
            }

            int[] swap =
                    previous;

            previous =
                    current;

            current =
                    swap;
        }

        return previous[
                second.length()
        ];
    }

    private record EvaluationResult(
            int groundTruthCharacters,
            int reconstructedCharacters,
            int distance,
            double cer,
            double accuracy) {
    }
}