package com.mycompany.codeextractionocr;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Comparator;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;

public class CodeExtractionOCR {

    public static void main(String[] args) {

        String videoPath =
                "C:\\ocr-test\\videos\\hello_tutorial.mp4";

        String framesFolder =
                "C:\\ocr-test\\frames";

        String processedFolder =
                "C:\\ocr-test\\processed";

        String resultsFolder =
                "C:\\ocr-test\\results";

        String combinedNoPreprocessing =
                resultsFolder
                + "\\all_frames_no_preprocessing.txt";

        String combinedResize =
                resultsFolder
                + "\\all_frames_resize.txt";

        String combinedThreshold =
                resultsFolder
                + "\\all_frames_threshold.txt";

        try {

            Files.createDirectories(Paths.get(framesFolder));
            Files.createDirectories(Paths.get(processedFolder));
            Files.createDirectories(Paths.get(resultsFolder));

            Files.deleteIfExists(
                    Paths.get(combinedNoPreprocessing)
            );

            Files.deleteIfExists(
                    Paths.get(combinedResize)
            );

            Files.deleteIfExists(
                    Paths.get(combinedThreshold)
            );

            /*
             * Extract frames from the video.
             */
            FrameExtractor.extractFrames(
                    videoPath,
                    framesFolder
            );

            /*
             * Configure Tesseract OCR.
             */
            ITesseract tesseract = new Tesseract();

            tesseract.setDatapath(
                    "C:\\Program Files\\Tesseract-OCR\\tessdata"
            );

            tesseract.setLanguage("eng");

            /*
             * Locate all PNG frames.
             */
            File folder = new File(framesFolder);

            File[] frameFiles = folder.listFiles(
                    (directory, name) ->
                            name.toLowerCase().endsWith(".png")
            );

            if (frameFiles == null
                    || frameFiles.length == 0) {

                System.out.println(
                        "No PNG frames were found."
                );

                return;
            }

            /*
             * Sort frames numerically:
             * frame_0, frame_1, frame_2, etc.
             */
            Arrays.sort(
                    frameFiles,
                    Comparator.comparingInt(
                            CodeExtractionOCR::getFrameNumber
                    )
            );

            System.out.println(
                    "Total frames found: "
                    + frameFiles.length
            );

            /*
             * Process every frame.
             */
            for (File frameFile : frameFiles) {

                String frameName =
                        frameFile.getName()
                                .replace(".png", "");

                System.out.println(
                        "\nProcessing: "
                        + frameFile.getName()
                );

                String originalImage =
                        frameFile.getAbsolutePath();

                String resizeImage =
                        processedFolder
                        + "\\"
                        + frameName
                        + "_resize.png";

                String thresholdImage =
                        processedFolder
                        + "\\"
                        + frameName
                        + "_threshold.png";

                String originalOutput =
                        resultsFolder
                        + "\\"
                        + frameName
                        + "_no_preprocessing.txt";

                String resizeOutput =
                        resultsFolder
                        + "\\"
                        + frameName
                        + "_resize.txt";

                String thresholdOutput =
                        resultsFolder
                        + "\\"
                        + frameName
                        + "_threshold.txt";

                /*
                 * Experiment 1:
                 * No preprocessing.
                 */
                String originalText = runOCR(
                        tesseract,
                        originalImage,
                        frameName
                        + " - No Preprocessing",
                        originalOutput
                );

                appendToCombinedFile(
                        combinedNoPreprocessing,
                        frameName,
                        originalText
                );

                /*
                 * Experiment 2:
                 * Grayscale and resize.
                 */
                ImagePreprocessor.preprocessResize(
                        originalImage,
                        resizeImage
                );

                String resizeText = runOCR(
                        tesseract,
                        resizeImage,
                        frameName
                        + " - Grayscale + Resize",
                        resizeOutput
                );

                appendToCombinedFile(
                        combinedResize,
                        frameName,
                        resizeText
                );

                /*
                 * Experiment 3:
                 * Grayscale, resize and threshold.
                 */
                ImagePreprocessor.preprocessThreshold(
                        originalImage,
                        thresholdImage
                );

                String thresholdText = runOCR(
                        tesseract,
                        thresholdImage,
                        frameName
                        + " - Grayscale + Resize + Threshold",
                        thresholdOutput
                );

                appendToCombinedFile(
                        combinedThreshold,
                        frameName,
                        thresholdText
                );
            }

            System.out.println(
                    "\nAll frames processed successfully."
            );

            System.out.println(
                    "\nCombined OCR files created:"
            );

            System.out.println(
                    combinedNoPreprocessing
            );

            System.out.println(
                    combinedResize
            );

            System.out.println(
                    combinedThreshold
            );

        } catch (Exception e) {

            System.out.println(
                    "Error while processing frames:"
            );

            e.printStackTrace();
        }
    }

    public static String runOCR(
        ITesseract tesseract,
        String imagePath,
        String experimentName,
        String outputTextPath)
        throws Exception {

    File imageFile = new File(imagePath);

    if (!imageFile.exists()) {

        throw new IllegalArgumentException(
                "Image not found: "
                + imagePath
        );
    }

    String text =
            tesseract.doOCR(imageFile);

    String cleanedText =
            CodePostProcessor.process(text);

    System.out.println(
            "\n================================="
    );

    System.out.println(experimentName);

    System.out.println(
            "================================="
    );

    System.out.println(text);

    Files.writeString(
            Paths.get(outputTextPath),
            text
    );

    String cleanedOutputPath =
            outputTextPath.replace(
                    ".txt",
                    "_cleaned.txt"
            );

    Files.writeString(
            Paths.get(cleanedOutputPath),
            cleanedText
    );

    System.out.println(
            "Saved OCR text: "
            + outputTextPath
    );

    System.out.println(
            "Saved cleaned OCR text: "
            + cleanedOutputPath
    );

    return text;
}

    public static void appendToCombinedFile(
            String combinedFilePath,
            String frameName,
            String text)
            throws Exception {

        Path path =
                Paths.get(combinedFilePath);

        String section =
                "\n=================================\n"
                + frameName
                + "\n"
                + "=================================\n"
                + text
                + "\n";

        Files.writeString(
                path,
                section,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }

    private static int getFrameNumber(
            File file) {

        try {

            String filename =
                    file.getName()
                            .replace("frame_", "")
                            .replace(".png", "");

            return Integer.parseInt(filename);

        } catch (NumberFormatException e) {

            return Integer.MAX_VALUE;
        }
    }
}