package com.mycompany.codeextractionocr;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.imageio.ImageIO;


public final class StableFrameSelector {

    private static final int DIFFERENCE_WIDTH = 160;
    private static final int DIFFERENCE_HEIGHT = 90;

    private static final int SHARPNESS_WIDTH = 320;
    private static final int SHARPNESS_HEIGHT = 180;

    /*
     * FrameExtractor currently extracts one frame every 250 ms.
     * Four frames therefore represent approximately one second.
     */
    private static final int FRAME_GROUP_SIZE = 4;

    private static final double SHARPNESS_FLOOR_RATIO = 0.55;

    private StableFrameSelector() {
    }

    public static SelectionSummary select(
            Path inputFolder,
            Path outputFolder,
            CodeRegion codeRegion,
            double duplicateThreshold)
            throws IOException {

        validateArguments(
                inputFolder,
                outputFolder,
                codeRegion,
                duplicateThreshold
        );

        Files.createDirectories(outputFolder);
        clearOldSelectedFrames(outputFolder);

        List<Path> inputFrames =
                findFrames(inputFolder);

        if (inputFrames.isEmpty()) {

            return new SelectionSummary(
                    0,
                    List.of(),
                    0,
                    0
            );
        }

        List<FrameCandidate> candidates =
                new ArrayList<>();

        for (Path framePath : inputFrames) {

            BufferedImage source =
                    ImageIO.read(framePath.toFile());

            if (source == null) {
                continue;
            }

            Rectangle area =
                    codeRegion.toRectangle(source);

            BufferedImage cropped =
                    copyRegion(source, area);

            double sharpness =
                    sharpnessScore(cropped);

            candidates.add(
                    new FrameCandidate(
                            framePath,
                            cropped,
                            sharpness
                    )
            );
        }

        if (candidates.isEmpty()) {

            return new SelectionSummary(
                    inputFrames.size(),
                    List.of(),
                    0,
                    inputFrames.size()
            );
        }

        double medianSharpness =
                medianSharpness(candidates);

        double minimumSharpness =
                medianSharpness
                * SHARPNESS_FLOOR_RATIO;


        List<FrameCandidate> sharpCandidates =
                new ArrayList<>();

        int blurredFrames = 0;

        for (int start = 0;
                start < candidates.size();
                start += FRAME_GROUP_SIZE) {

            int end =
                    Math.min(
                            start + FRAME_GROUP_SIZE,
                            candidates.size()
                    );

            List<FrameCandidate> group =
                    candidates.subList(start, end);

            FrameCandidate sharpest =
                    group.stream()
                            .max(
                                    Comparator.comparingDouble(
                                            FrameCandidate::sharpness
                                    )
                            )
                            .orElse(null);

            if (sharpest == null) {
                continue;
            }

            blurredFrames += group.size() - 1;

            if (sharpest.sharpness()
                    < minimumSharpness) {

                blurredFrames++;
                continue;
            }

            sharpCandidates.add(sharpest);
        }

        List<FrameCandidate> selectedCandidates =
                new ArrayList<>();

        int duplicateFrames = 0;

        for (FrameCandidate candidate : sharpCandidates) {

            if (selectedCandidates.isEmpty()) {

                selectedCandidates.add(candidate);
                continue;
            }

            int previousIndex =
                    selectedCandidates.size() - 1;

            FrameCandidate previous =
                    selectedCandidates.get(previousIndex);

            double visualDifference =
                    difference(
                            previous.image(),
                            candidate.image()
                    );

            if (visualDifference
                    <= duplicateThreshold) {

                duplicateFrames++;

                if (candidate.sharpness()
                        > previous.sharpness()) {

                    selectedCandidates.set(
                            previousIndex,
                            candidate
                    );
                }

                continue;
            }

            selectedCandidates.add(candidate);
        }

        List<Path> selectedPaths =
                new ArrayList<>();

        for (FrameCandidate candidate
                : selectedCandidates) {

            Path outputPath =
                    outputFolder.resolve(
                            candidate.sourcePath()
                                    .getFileName()
                    );

            boolean written =
                    ImageIO.write(
                            candidate.image(),
                            "png",
                            outputPath.toFile()
                    );

            if (!written) {

                throw new IOException(
                        "Could not save selected frame: "
                        + outputPath
                );
            }

            selectedPaths.add(outputPath);

            System.out.printf(
                    "Selected frame: %s | sharpness: %.2f%n",
                    outputPath,
                    candidate.sharpness()
            );
        }

        return new SelectionSummary(
                inputFrames.size(),
                List.copyOf(selectedPaths),
                duplicateFrames,
                blurredFrames
        );
    }

    public static double difference(
            BufferedImage first,
            BufferedImage second) {

        BufferedImage firstThumbnail =
                resizeGreyscale(
                        first,
                        DIFFERENCE_WIDTH,
                        DIFFERENCE_HEIGHT
                );

        BufferedImage secondThumbnail =
                resizeGreyscale(
                        second,
                        DIFFERENCE_WIDTH,
                        DIFFERENCE_HEIGHT
                );

        long totalDifference = 0;

        for (int y = 0;
                y < DIFFERENCE_HEIGHT;
                y++) {

            for (int x = 0;
                    x < DIFFERENCE_WIDTH;
                    x++) {

                int firstGrey =
                        grey(
                                firstThumbnail
                                        .getRGB(x, y)
                        );

                int secondGrey =
                        grey(
                                secondThumbnail
                                        .getRGB(x, y)
                        );

                totalDifference +=
                        Math.abs(
                                firstGrey
                                - secondGrey
                        );
            }
        }

        return totalDifference
                / (255.0
                * DIFFERENCE_WIDTH
                * DIFFERENCE_HEIGHT);
    }

    public static double sharpnessScore(
            BufferedImage source) {

        BufferedImage image =
                resizeGreyscale(
                        source,
                        SHARPNESS_WIDTH,
                        SHARPNESS_HEIGHT
                );

        int sampleCount =
                (SHARPNESS_WIDTH - 2)
                * (SHARPNESS_HEIGHT - 2);

        if (sampleCount <= 0) {
            return 0.0;
        }

        double sum = 0.0;
        double squaredSum = 0.0;

        for (int y = 1;
                y < SHARPNESS_HEIGHT - 1;
                y++) {

            for (int x = 1;
                    x < SHARPNESS_WIDTH - 1;
                    x++) {

                int centre =
                        grey(image.getRGB(x, y));

                int left =
                        grey(image.getRGB(x - 1, y));

                int right =
                        grey(image.getRGB(x + 1, y));

                int above =
                        grey(image.getRGB(x, y - 1));

                int below =
                        grey(image.getRGB(x, y + 1));

                int laplacian =
                        (4 * centre)
                        - left
                        - right
                        - above
                        - below;

                sum += laplacian;

                squaredSum +=
                        (double) laplacian
                        * laplacian;
            }
        }

        double mean =
                sum / sampleCount;

        return (squaredSum / sampleCount)
                - (mean * mean);
    }

    private static List<Path> findFrames(
            Path inputFolder)
            throws IOException {

        try (var stream =
                Files.list(inputFolder)) {

            return stream
                    .filter(Files::isRegularFile)
                    .filter(path ->
                            path.getFileName()
                                    .toString()
                                    .toLowerCase()
                                    .matches(
                                            "frame_\\d+\\.png"
                                    )
                    )
                    .sorted(
                            Comparator.comparingInt(
                                    StableFrameSelector
                                            ::frameNumber
                            )
                    )
                    .toList();
        }
    }

    private static double medianSharpness(
            List<FrameCandidate> candidates) {

        List<Double> scores =
                candidates.stream()
                        .map(FrameCandidate::sharpness)
                        .sorted()
                        .toList();

        int middle =
                scores.size() / 2;

        if (scores.size() % 2 == 1) {
            return scores.get(middle);
        }

        return (
                scores.get(middle - 1)
                + scores.get(middle)
                ) / 2.0;
    }

    private static BufferedImage copyRegion(
            BufferedImage source,
            Rectangle area) {

        BufferedImage result =
                new BufferedImage(
                        area.width,
                        area.height,
                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D graphics =
                result.createGraphics();

        graphics.drawImage(
                source,
                0,
                0,
                area.width,
                area.height,
                area.x,
                area.y,
                area.x + area.width,
                area.y + area.height,
                null
        );

        graphics.dispose();

        return result;
    }

    private static BufferedImage resizeGreyscale(
            BufferedImage source,
            int width,
            int height) {

        BufferedImage result =
                new BufferedImage(
                        width,
                        height,
                        BufferedImage.TYPE_BYTE_GRAY
                );

        Graphics2D graphics =
                result.createGraphics();

        graphics.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR
        );

        graphics.setRenderingHint(
                RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY
        );

        graphics.drawImage(
                source,
                0,
                0,
                width,
                height,
                null
        );

        graphics.dispose();

        return result;
    }

    private static int grey(int rgb) {

        int red =
                (rgb >> 16) & 0xff;

        int green =
                (rgb >> 8) & 0xff;

        int blue =
                rgb & 0xff;

        return (
                299 * red
                + 587 * green
                + 114 * blue
                ) / 1000;
    }

    private static int frameNumber(
            Path path) {

        String filename =
                path.getFileName()
                        .toString();

        String numericPart =
                filename
                        .replace("frame_", "")
                        .replace(".png", "");

        try {

            return Integer.parseInt(
                    numericPart
            );

        } catch (NumberFormatException exception) {

            return Integer.MAX_VALUE;
        }
    }

    private static void clearOldSelectedFrames(
            Path outputFolder)
            throws IOException {

        try (var stream =
                Files.list(outputFolder)) {

            List<Path> oldFrames =
                    stream
                            .filter(Files::isRegularFile)
                            .filter(path ->
                                    path.getFileName()
                                            .toString()
                                            .toLowerCase()
                                            .matches(
                                                    "frame_\\d+\\.png"
                                            )
                            )
                            .toList();

            for (Path frame : oldFrames) {
                Files.deleteIfExists(frame);
            }
        }
    }

    private static void validateArguments(
            Path inputFolder,
            Path outputFolder,
            CodeRegion codeRegion,
            double duplicateThreshold) {

        if (inputFolder == null
                || !Files.isDirectory(inputFolder)) {

            throw new IllegalArgumentException(
                    "Input frame folder is invalid."
            );
        }

        if (outputFolder == null) {

            throw new IllegalArgumentException(
                    "Output folder must not be null."
            );
        }

        if (codeRegion == null) {

            throw new IllegalArgumentException(
                    "Code region must not be null."
            );
        }

        if (duplicateThreshold < 0
                || duplicateThreshold > 1) {

            throw new IllegalArgumentException(
                    "Duplicate threshold must be between 0 and 1."
            );
        }
    }

    private record FrameCandidate(
            Path sourcePath,
            BufferedImage image,
            double sharpness) {
    }

    public record SelectionSummary(
            int inputFrames,
            List<Path> selectedFrames,
            int duplicateFrames,
            int blurredFrames) {
    }
}