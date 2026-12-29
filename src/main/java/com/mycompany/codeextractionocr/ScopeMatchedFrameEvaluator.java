package com.mycompany.codeextractionocr;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;


public final class ScopeMatchedFrameEvaluator {

    private static final String[] FRAME_IDS = {
        "frame_0002",
        "frame_0015",
        "frame_0031",
        "frame_0044"
    };

    private static final Path GROUND_TRUTH_FOLDER =
            Paths.get("C:\\ocr-test\\frame_ground_truth");

    private static final Path OCR_RESULTS_FOLDER =
            Paths.get(
                    "C:\\Major Project\\TestingFrontend\\"
                    + "video_extraction_20260819_223224\\results"
            );

    private static final double ANCHOR_THRESHOLD = 0.45;

    private static final double GAP_PENALTY = 0.35;

    private ScopeMatchedFrameEvaluator() {
    }

    public static void main(String[] args) {

        try {

            evaluateAll();

        } catch (Exception exception) {

            System.out.println(
                    "Scope-matched frame evaluation failed."
            );

            exception.printStackTrace();
        }
    }

    private static void evaluateAll()
            throws Exception {

        validateFolder(
                GROUND_TRUTH_FOLDER,
                "Ground-truth"
        );

        validateFolder(
                OCR_RESULTS_FOLDER,
                "OCR results"
        );

        List<FrameResult> results =
                new ArrayList<>();

        System.out.println(
                "=========================================================================="
        );

        System.out.println(
                "SCOPE-MATCHED FRAME OCR EVALUATION"
        );

        System.out.println(
                "=========================================================================="
        );

        System.out.printf(
                "%-12s %-10s %-10s %-10s %-12s %-12s%n",
                "Frame",
                "GT chars",
                "OCR chars",
                "Distance",
                "CER (%)",
                "Accuracy (%)"
        );

        System.out.println(
                "--------------------------------------------------------------------------"
        );

        for (String frameId : FRAME_IDS) {

            FrameResult result =
                    evaluateFrame(frameId);

            results.add(result);

            System.out.printf(
                    Locale.US,
                    "%-12s %-10d %-10d %-10d %-12.2f %-12.2f%n",
                    result.frameId(),
                    result.exact().groundTruthCharacters(),
                    result.exact().ocrCharacters(),
                    result.exact().distance(),
                    result.exact().cer() * 100.0,
                    result.exact().accuracy() * 100.0
            );

            System.out.printf(
                    Locale.US,
                    "  layout-normalised: CER %.2f%%, Accuracy %.2f%%, OCR lines %d-%d%n",
                    result.layoutNormalised().cer() * 100.0,
                    result.layoutNormalised().accuracy() * 100.0,
                    result.scopeStartLine() + 1,
                    result.scopeEndLine() + 1
            );
        }

        System.out.println(
                "=========================================================================="
        );

        printAverages(results);

        Path csvOutput =
                OCR_RESULTS_FOLDER.resolve(
                        "scope_matched_frame_evaluation.csv"
                );

        saveCsv(
                csvOutput,
                results
        );

        System.out.println();

        System.out.println(
                "CSV saved to:"
        );

        System.out.println(
                csvOutput.toAbsolutePath()
        );
    }

    private static FrameResult evaluateFrame(
            String frameId)
            throws Exception {

        Path groundTruthFile =
                GROUND_TRUTH_FOLDER.resolve(
                        frameId
                        + "_ground_truth.txt"
                );

        Path ocrFile =
                findOcrFile(frameId);

        validateFile(
                groundTruthFile,
                "Ground-truth"
        );

        validateFile(
                ocrFile,
                "OCR"
        );

        String groundTruth =
                Files.readString(
                        groundTruthFile,
                        StandardCharsets.UTF_8
                );

        String ocr =
                Files.readString(
                        ocrFile,
                        StandardCharsets.UTF_8
                );

        List<String> gtLines =
                nonBlankLines(groundTruth);

        List<String> ocrLines =
                nonBlankLines(ocr);

        Scope scope =
                locateComparableScope(
                        gtLines,
                        ocrLines
                );

        List<String> scopedOcrLines =
                ocrLines.subList(
                        scope.start(),
                        scope.end() + 1
                );

        String exactGroundTruth =
                String.join(
                        "\n",
                        gtLines
                );

        String exactOcr =
                String.join(
                        "\n",
                        scopedOcrLines
                );

        Metrics exact =
                calculateMetrics(
                        exactGroundTruth,
                        exactOcr
                );

        String layoutGroundTruth =
                normaliseLayout(
                        exactGroundTruth
                );

        String layoutOcr =
                normaliseLayout(
                        exactOcr
                );

        Metrics layout =
                calculateMetrics(
                        layoutGroundTruth,
                        layoutOcr
                );

        return new FrameResult(
                frameId,
                groundTruthFile,
                ocrFile,
                scope.start(),
                scope.end(),
                exact,
                layout
        );
    }

    private static Path findOcrFile(
            String frameId) {

        String[] candidates = {
            frameId + "_cleaned.txt",
            frameId + "_no_preprocessing_cleaned.txt",
            frameId + "_raw_cleaned.txt",
            frameId + ".txt"
        };

        for (String candidate : candidates) {

            Path path =
                    OCR_RESULTS_FOLDER.resolve(
                            candidate
                    );

            if (Files.isRegularFile(path)) {
                return path;
            }
        }

        try (var stream =
                Files.list(OCR_RESULTS_FOLDER)) {

            return stream
                    .filter(Files::isRegularFile)
                    .filter(path ->
                            path.getFileName()
                                    .toString()
                                    .startsWith(frameId)
                    )
                    .filter(path ->
                            path.getFileName()
                                    .toString()
                                    .contains("cleaned")
                    )
                    .sorted(
                            Comparator.comparing(
                                    path ->
                                            path.getFileName()
                                                    .toString()
                            )
                    )
                    .findFirst()
                    .orElse(
                            OCR_RESULTS_FOLDER.resolve(
                                    frameId
                                    + "_cleaned.txt"
                            )
                    );

        } catch (Exception exception) {

            return OCR_RESULTS_FOLDER.resolve(
                    frameId
                    + "_cleaned.txt"
            );
        }
    }

    private static Scope locateComparableScope(
            List<String> groundTruth,
            List<String> ocr) {

        if (ocr.isEmpty()) {
            return new Scope(0, 0);
        }

        if (groundTruth.isEmpty()) {
            return new Scope(
                    0,
                    ocr.size() - 1
            );
        }

        int rows =
                groundTruth.size();

        int columns =
                ocr.size();

        double[][] score =
                new double[rows + 1][columns + 1];

        Direction[][] direction =
                new Direction[rows + 1][columns + 1];

        for (int row = 1;
                row <= rows;
                row++) {

            score[row][0] =
                    score[row - 1][0]
                    - GAP_PENALTY;

            direction[row][0] =
                    Direction.UP;
        }

        for (int column = 1;
                column <= columns;
                column++) {

            score[0][column] =
                    score[0][column - 1]
                    - GAP_PENALTY;

            direction[0][column] =
                    Direction.LEFT;
        }

        for (int row = 1;
                row <= rows;
                row++) {

            for (int column = 1;
                    column <= columns;
                    column++) {

                double similarity =
                        lineSimilarity(
                                groundTruth.get(row - 1),
                                ocr.get(column - 1)
                        );

                double diagonal =
                        score[row - 1][column - 1]
                        + (2.0 * similarity - 0.75);

                double up =
                        score[row - 1][column]
                        - GAP_PENALTY;

                double left =
                        score[row][column - 1]
                        - GAP_PENALTY;

                if (diagonal >= up
                        && diagonal >= left) {

                    score[row][column] =
                            diagonal;

                    direction[row][column] =
                            Direction.DIAGONAL;

                } else if (up >= left) {

                    score[row][column] =
                            up;

                    direction[row][column] =
                            Direction.UP;

                } else {

                    score[row][column] =
                            left;

                    direction[row][column] =
                            Direction.LEFT;
                }
            }
        }

        int row = rows;
        int column = columns;

        List<Integer> anchorOcrIndices =
                new ArrayList<>();

        while (row > 0
                || column > 0) {

            Direction current =
                    direction[row][column];

            if (row > 0
                    && column > 0
                    && current
                    == Direction.DIAGONAL) {

                double similarity =
                        lineSimilarity(
                                groundTruth.get(row - 1),
                                ocr.get(column - 1)
                        );

                if (similarity
                        >= ANCHOR_THRESHOLD) {

                    anchorOcrIndices.add(
                            column - 1
                    );
                }

                row--;
                column--;

            } else if (row > 0
                    && (column == 0
                    || current
                    == Direction.UP)) {

                row--;

            } else if (column > 0) {

                column--;

            } else {

                break;
            }
        }

        if (anchorOcrIndices.isEmpty()) {

            return new Scope(
                    0,
                    ocr.size() - 1
            );
        }

        int start =
                anchorOcrIndices.stream()
                        .min(Integer::compareTo)
                        .orElse(0);

        int end =
                anchorOcrIndices.stream()
                        .max(Integer::compareTo)
                        .orElse(
                                ocr.size() - 1
                        );

        start =
                Math.max(
                        0,
                        start - 1
                );

        end =
                Math.min(
                        ocr.size() - 1,
                        end + 1
                );

        return new Scope(
                start,
                end
        );
    }

    private static Metrics calculateMetrics(
            String groundTruth,
            String ocr) {

        int distance =
                levenshtein(
                        groundTruth,
                        ocr
                );

        int gtCharacters =
                groundTruth.length();

        int ocrCharacters =
                ocr.length();

        double cer;

        if (gtCharacters == 0) {

            cer =
                    ocrCharacters == 0
                    ? 0.0
                    : 1.0;

        } else {

            cer =
                    (double) distance
                    / gtCharacters;
        }

        double accuracy =
                Math.max(
                        0.0,
                        1.0 - cer
                );

        return new Metrics(
                gtCharacters,
                ocrCharacters,
                distance,
                cer,
                accuracy
        );
    }

    private static String normaliseLayout(
            String text) {

        return text.lines()
                .map(String::strip)
                .map(line ->
                        line.replaceAll(
                                "[ \\t]+",
                                " "
                        )
                )
                .filter(line ->
                        !line.isBlank()
                )
                .reduce(
                        (left, right) ->
                                left
                                + "\n"
                                + right
                )
                .orElse("");
    }

    private static List<String> nonBlankLines(
            String text) {

        return text
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .lines()
                .map(String::stripTrailing)
                .filter(line ->
                        !line.isBlank()
                )
                .toList();
    }

    private static double lineSimilarity(
            String first,
            String second) {

        String left =
                normaliseLineForMatching(
                        first
                );

        String right =
                normaliseLineForMatching(
                        second
                );

        if (left.equals(right)) {
            return 1.0;
        }

        int maximum =
                Math.max(
                        left.length(),
                        right.length()
                );

        if (maximum == 0) {
            return 1.0;
        }

        int distance =
                levenshtein(
                        left,
                        right
                );

        return Math.max(
                0.0,
                1.0
                - ((double) distance
                / maximum)
        );
    }

    private static String normaliseLineForMatching(
            String line) {

        return line
                .strip()
                .replaceAll(
                        "\\s+",
                        " "
                )
                .replace('“', '"')
                .replace('”', '"')
                .replace('‘', '\'')
                .replace('’', '\'')
                .replace('–', '-')
                .replace('—', '-')
                .toLowerCase();
    }

    private static int levenshtein(
            String first,
            String second) {

        if (second.length()
                > first.length()) {

            String temporary =
                    first;

            first =
                    second;

            second =
                    temporary;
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

                current[column] =
                        Math.min(
                                Math.min(
                                        previous[column] + 1,
                                        current[column - 1] + 1
                                ),
                                previous[column - 1]
                                + substitutionCost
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

    private static void printAverages(
            List<FrameResult> results) {

        if (results.isEmpty()) {
            return;
        }

        double exactCer =
                results.stream()
                        .mapToDouble(
                                result ->
                                        result.exact()
                                                .cer()
                        )
                        .average()
                        .orElse(0.0);

        double exactAccuracy =
                results.stream()
                        .mapToDouble(
                                result ->
                                        result.exact()
                                                .accuracy()
                        )
                        .average()
                        .orElse(0.0);

        double layoutCer =
                results.stream()
                        .mapToDouble(
                                result ->
                                        result.layoutNormalised()
                                                .cer()
                        )
                        .average()
                        .orElse(0.0);

        double layoutAccuracy =
                results.stream()
                        .mapToDouble(
                                result ->
                                        result.layoutNormalised()
                                                .accuracy()
                        )
                        .average()
                        .orElse(0.0);

        System.out.println(
                "AVERAGE RESULTS"
        );

        System.out.printf(
                Locale.US,
                "Exact average CER: %.2f%%%n",
                exactCer * 100.0
        );

        System.out.printf(
                Locale.US,
                "Exact average accuracy: %.2f%%%n",
                exactAccuracy * 100.0
        );

        System.out.printf(
                Locale.US,
                "Layout-normalised average CER: %.2f%%%n",
                layoutCer * 100.0
        );

        System.out.printf(
                Locale.US,
                "Layout-normalised average accuracy: %.2f%%%n",
                layoutAccuracy * 100.0
        );

        System.out.println(
                "=========================================================================="
        );
    }

    private static void saveCsv(
            Path output,
            List<FrameResult> results)
            throws Exception {

        StringBuilder csv =
                new StringBuilder();

        csv.append(
                "Frame,Ground Truth File,OCR File,Scope Start Line,Scope End Line,"
        );

        csv.append(
                "Exact GT Characters,Exact OCR Characters,Exact Distance,"
        );

        csv.append(
                "Exact CER (%),Exact Accuracy (%),"
        );

        csv.append(
                "Layout CER (%),Layout Accuracy (%)"
        );

        csv.append(
                System.lineSeparator()
        );

        for (FrameResult result : results) {

            csv.append(result.frameId())
                    .append(",")
                    .append(csvEscape(
                            result.groundTruthFile()
                                    .toString()
                    ))
                    .append(",")
                    .append(csvEscape(
                            result.ocrFile()
                                    .toString()
                    ))
                    .append(",")
                    .append(
                            result.scopeStartLine() + 1
                    )
                    .append(",")
                    .append(
                            result.scopeEndLine() + 1
                    )
                    .append(",")
                    .append(
                            result.exact()
                                    .groundTruthCharacters()
                    )
                    .append(",")
                    .append(
                            result.exact()
                                    .ocrCharacters()
                    )
                    .append(",")
                    .append(
                            result.exact()
                                    .distance()
                    )
                    .append(",")
                    .append(
                            String.format(
                                    Locale.US,
                                    "%.2f",
                                    result.exact()
                                            .cer()
                                            * 100.0
                            )
                    )
                    .append(",")
                    .append(
                            String.format(
                                    Locale.US,
                                    "%.2f",
                                    result.exact()
                                            .accuracy()
                                            * 100.0
                            )
                    )
                    .append(",")
                    .append(
                            String.format(
                                    Locale.US,
                                    "%.2f",
                                    result.layoutNormalised()
                                            .cer()
                                            * 100.0
                            )
                    )
                    .append(",")
                    .append(
                            String.format(
                                    Locale.US,
                                    "%.2f",
                                    result.layoutNormalised()
                                            .accuracy()
                                            * 100.0
                            )
                    )
                    .append(
                            System.lineSeparator()
                    );
        }

        Files.writeString(
                output,
                csv.toString(),
                StandardCharsets.UTF_8
        );
    }

    private static String csvEscape(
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

    private static void validateFolder(
            Path folder,
            String description) {

        if (!Files.isDirectory(folder)) {

            throw new IllegalArgumentException(
                    description
                    + " folder not found: "
                    + folder
            );
        }
    }

    private static void validateFile(
            Path file,
            String description) {

        if (!Files.isRegularFile(file)) {

            throw new IllegalArgumentException(
                    description
                    + " file not found: "
                    + file
            );
        }
    }

    private enum Direction {
        DIAGONAL,
        UP,
        LEFT
    }

    private record Scope(
            int start,
            int end) {
    }

    private record Metrics(
            int groundTruthCharacters,
            int ocrCharacters,
            int distance,
            double cer,
            double accuracy) {
    }

    private record FrameResult(
            String frameId,
            Path groundTruthFile,
            Path ocrFile,
            int scopeStartLine,
            int scopeEndLine,
            Metrics exact,
            Metrics layoutNormalised) {
    }
}
