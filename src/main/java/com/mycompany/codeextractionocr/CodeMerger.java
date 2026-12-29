package com.mycompany.codeextractionocr;

import java.util.ArrayList;
import java.util.List;


public final class CodeMerger {

    private static final double MATCH_THRESHOLD = 0.68;

    private static final double STRONG_MATCH_THRESHOLD = 0.78;

    private static final int ALIGNMENT_WINDOW = 40;

    private CodeMerger() {
    }

    public static String merge(List<String> snapshots) {

        if (snapshots == null || snapshots.isEmpty()) {
            return "";
        }

        List<String> reconstructed = new ArrayList<>();

        for (String snapshot : snapshots) {

            List<String> incoming =
                    meaningfulLines(snapshot);

            if (incoming.isEmpty()) {
                continue;
            }

            if (reconstructed.isEmpty()) {
                reconstructed.addAll(incoming);
                continue;
            }

            mergeSnapshot(
                    reconstructed,
                    incoming
            );
        }

        return String.join(
                System.lineSeparator(),
                reconstructed
        ).strip();
    }

    private static void mergeSnapshot(
            List<String> reconstructed,
            List<String> incoming) {

        int existingStart =
                Math.max(
                        0,
                        reconstructed.size()
                        - ALIGNMENT_WINDOW
                );

        List<String> existingWindow =
                new ArrayList<>(
                        reconstructed.subList(
                                existingStart,
                                reconstructed.size()
                        )
                );

        AlignmentResult alignment =
                align(
                        existingWindow,
                        incoming
                );

        if (alignment.matchCount() == 0) {
            return;
        }

        double averageSimilarity =
                alignment.totalSimilarity()
                / alignment.matchCount();

        if (averageSimilarity < MATCH_THRESHOLD) {
            return;
        }

        for (LineMatch match : alignment.matches()) {

            int globalExistingIndex =
                    existingStart
                    + match.existingIndex();

            String oldLine =
                    reconstructed.get(
                            globalExistingIndex
                    );

            String newLine =
                    incoming.get(
                            match.incomingIndex()
                    );

            if (match.similarity()
                    >= STRONG_MATCH_THRESHOLD) {

                String better =
                        chooseBetterLine(
                                oldLine,
                                newLine
                        );

                reconstructed.set(
                        globalExistingIndex,
                        better
                );
            }
        }

        int lastMatchedIncoming =
                alignment.lastIncomingIndex();

        for (int index =
                lastMatchedIncoming + 1;
                index < incoming.size();
                index++) {

            String candidate =
                    incoming.get(index);

            if (!candidate.isBlank()
                    && !isRecentDuplicate(
                            reconstructed,
                            candidate
                    )) {

                reconstructed.add(candidate);
            }
        }
    }

    private static AlignmentResult align(
            List<String> existing,
            List<String> incoming) {

        int rows =
                existing.size();

        int columns =
                incoming.size();

        double[][] score =
                new double[rows + 1][columns + 1];

        Direction[][] direction =
                new Direction[rows + 1][columns + 1];

        for (int row = 1;
                row <= rows;
                row++) {

            direction[row][0] =
                    Direction.UP;
        }

        for (int column = 1;
                column <= columns;
                column++) {

            direction[0][column] =
                    Direction.LEFT;
        }

        for (int row = 1;
                row <= rows;
                row++) {

            for (int column = 1;
                    column <= columns;
                    column++) {

                String existingLine =
                        existing.get(row - 1);

                String incomingLine =
                        incoming.get(column - 1);

                double similarity =
                        lineSimilarity(
                                existingLine,
                                incomingLine
                        );

                double diagonalScore =
                        score[row - 1][column - 1];

                if (similarity
                        >= MATCH_THRESHOLD) {

                    diagonalScore += similarity;
                } else {
                    diagonalScore -= 0.40;
                }

                double upScore =
                        score[row - 1][column]
                        - 0.15;

                double leftScore =
                        score[row][column - 1]
                        - 0.15;

                if (diagonalScore >= upScore
                        && diagonalScore >= leftScore) {

                    score[row][column] =
                            diagonalScore;

                    direction[row][column] =
                            Direction.DIAGONAL;

                } else if (upScore >= leftScore) {

                    score[row][column] =
                            upScore;

                    direction[row][column] =
                            Direction.UP;

                } else {

                    score[row][column] =
                            leftScore;

                    direction[row][column] =
                            Direction.LEFT;
                }
            }
        }

        List<LineMatch> reversedMatches =
                new ArrayList<>();

        int row = rows;
        int column = columns;

        while (row > 0 && column > 0) {

            Direction current =
                    direction[row][column];

            if (current
                    == Direction.DIAGONAL) {

                double similarity =
                        lineSimilarity(
                                existing.get(row - 1),
                                incoming.get(column - 1)
                        );

                if (similarity
                        >= MATCH_THRESHOLD) {

                    reversedMatches.add(
                            new LineMatch(
                                    row - 1,
                                    column - 1,
                                    similarity
                            )
                    );
                }

                row--;
                column--;

            } else if (current
                    == Direction.UP) {

                row--;

            } else {

                column--;
            }
        }

        List<LineMatch> matches =
                new ArrayList<>();

        for (int index =
                reversedMatches.size() - 1;
                index >= 0;
                index--) {

            matches.add(
                    reversedMatches.get(index)
            );
        }

        double totalSimilarity = 0.0;

        int lastIncomingIndex = -1;

        for (LineMatch match : matches) {

            totalSimilarity +=
                    match.similarity();

            lastIncomingIndex =
                    Math.max(
                            lastIncomingIndex,
                            match.incomingIndex()
                    );
        }

        return new AlignmentResult(
                matches,
                totalSimilarity,
                matches.size(),
                lastIncomingIndex
        );
    }

    private static boolean isRecentDuplicate(
            List<String> reconstructed,
            String candidate) {

        int start =
                Math.max(
                        0,
                        reconstructed.size() - 15
                );

        for (int index = start;
                index < reconstructed.size();
                index++) {

            double similarity =
                    lineSimilarity(
                            reconstructed.get(index),
                            candidate
                    );

            if (similarity >= 0.84) {
                return true;
            }
        }

        return false;
    }

    private static String chooseBetterLine(
            String first,
            String second) {

        int firstScore =
                qualityScore(first);

        int secondScore =
                qualityScore(second);

        if (secondScore > firstScore) {
            return second;
        }

        return first;
    }

    private static int qualityScore(
            String line) {

        if (line == null
                || line.isBlank()) {

            return Integer.MIN_VALUE;
        }

        int score = 100;

        for (char character :
                line.toCharArray()) {

            if (character == '\uFFFD') {
                score -= 30;
            }

            if (character == '“'
                    || character == '”'
                    || character == '‘'
                    || character == '’') {

                score -= 5;
            }

            if (character == '€'
                    || character == '©'
                    || character == '™') {

                score -= 10;
            }

            if (Character.isISOControl(
                    character)
                    && character != '\t') {

                score -= 15;
            }
        }

        String[] suspiciousFragments = {
            "SPATH",
            "SHOME",
            "SAPP",
            "SUSR",
            "STDER",
            "outut",
            "RECIRECT",
            "€XPECT",
            "�"
        };

        for (String fragment :
                suspiciousFragments) {

            if (line.contains(fragment)) {
                score -= 8;
            }
        }

        if (balanced(line, '(', ')')) {
            score += 2;
        }

        if (balanced(line, '[', ']')) {
            score += 2;
        }

        if (balanced(line, '{', '}')) {
            score += 2;
        }

        score +=
                Math.min(
                        line.length(),
                        80
                ) / 12;

        return score;
    }

    private static boolean balanced(
            String line,
            char opening,
            char closing) {

        int count = 0;

        for (char character :
                line.toCharArray()) {

            if (character == opening) {
                count++;
            }

            if (character == closing) {
                count--;
            }

            if (count < 0) {
                return false;
            }
        }

        return count == 0;
    }

    private static List<String> meaningfulLines(
            String text) {

        if (text == null
                || text.isBlank()) {

            return List.of();
        }

        return text.lines()
                .map(CodeMerger::standardiseCharacters)
                .map(String::stripTrailing)
                .filter(line -> !line.isBlank())
                .toList();
    }

    private static String standardiseCharacters(
            String line) {

        return line
                .replace('“', '"')
                .replace('”', '"')
                .replace('‘', '\'')
                .replace('’', '\'')
                .replace('–', '-')
                .replace('—', '-')
                .replace('\u00A0', ' ');
    }

    private static double lineSimilarity(
            String first,
            String second) {

        String left =
                normalise(first);

        String right =
                normalise(second);

        if (left.equals(right)) {
            return 1.0;
        }

        int maximumLength =
                Math.max(
                        left.length(),
                        right.length()
                );

        if (maximumLength == 0) {
            return 1.0;
        }

        int distance =
                levenshtein(
                        left,
                        right
                );

        return 1.0
                - ((double) distance
                / maximumLength);
    }

    private static String normalise(
            String line) {

        if (line == null) {
            return "";
        }

        return standardiseCharacters(line)
                .strip()
                .replaceAll("\\s+", " ")
                .replace("0S", "OS")
                .replace("SPATH", "$PATH")
                .replace("SHOME", "$HOME")
                .replace("SAPP_NAME", "$APP_NAME")
                .replace("SUSR_DIRECTORY",
                         "$USR_DIRECTORY")
                .toLowerCase();
    }

    private static int levenshtein(
            String first,
            String second) {

        int[] previous =
                new int[second.length() + 1];

        int[] current =
                new int[second.length() + 1];

        for (int column = 0;
                column <= second.length();
                column++) {

            previous[column] = column;
        }

        for (int row = 1;
                row <= first.length();
                row++) {

            current[0] = row;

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

    private enum Direction {
        DIAGONAL,
        UP,
        LEFT
    }

    private record LineMatch(
            int existingIndex,
            int incomingIndex,
            double similarity) {
    }

    private record AlignmentResult(
            List<LineMatch> matches,
            double totalSimilarity,
            int matchCount,
            int lastIncomingIndex) {
    }
}