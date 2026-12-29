package com.mycompany.codeextractionocr;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.Java2DFrameConverter;

public final class FrameExtractor {

    /*
     * Default extraction interval.
     * 250 milliseconds means approximately four candidate
     * frames per second.
     */
    private static final long DEFAULT_INTERVAL_MILLISECONDS = 250;

    private FrameExtractor() {
    }
    public static int extractFrames(
            String videoPath,
            String outputFolder) {

        return extractFrames(
                videoPath,
                outputFolder,
                DEFAULT_INTERVAL_MILLISECONDS
        );
    }

    public static int extractFrames(
            String videoPath,
            String outputFolder,
            long intervalMilliseconds) {

        validateArguments(
                videoPath,
                outputFolder,
                intervalMilliseconds
        );

        File videoFile = new File(videoPath);

        if (!videoFile.isFile()) {

            throw new IllegalArgumentException(
                    "Video file not found: "
                    + videoPath
            );
        }

        File folder = new File(outputFolder);

        if (!folder.exists() && !folder.mkdirs()) {

            throw new IllegalStateException(
                    "Could not create output folder: "
                    + outputFolder
            );
        }

        clearOldFrames(folder);

        FFmpegFrameGrabber grabber = null;
        Java2DFrameConverter converter = null;

        int savedFrameCount = 0;

        try {

            grabber =
                    new FFmpegFrameGrabber(videoFile);

            grabber.start();

            converter =
                    new Java2DFrameConverter();

            /*
             * FFmpeg timestamps use microseconds.
             */
            long intervalMicroseconds =
                    intervalMilliseconds * 1_000L;

            long nextRequiredTimestamp = 0L;

            Frame frame;

            while ((frame = grabber.grabImage()) != null) {

                long currentTimestamp =
                        grabber.getTimestamp();

                if (currentTimestamp
                        < nextRequiredTimestamp) {

                    continue;
                }

                BufferedImage bufferedImage =
                        converter.convert(frame);

                if (bufferedImage == null) {
                    continue;
                }

                File outputFile =
                        new File(
                                folder,
                                String.format(
                                        "frame_%04d.png",
                                        savedFrameCount
                                )
                        );

                boolean written =
                        ImageIO.write(
                                bufferedImage,
                                "png",
                                outputFile
                        );

                if (!written) {

                    throw new IOException(
                            "Could not save frame: "
                            + outputFile
                                    .getAbsolutePath()
                    );
                }

                System.out.println(
                        "Saved frame: "
                        + outputFile.getAbsolutePath()
                        + " at "
                        + String.format(
                                "%.2f",
                                currentTimestamp
                                / 1_000_000.0
                        )
                        + " seconds"
                );

                savedFrameCount++;

                nextRequiredTimestamp =
                        currentTimestamp
                        + intervalMicroseconds;
            }

            System.out.println(
                    "Frame extraction completed."
            );

            System.out.println(
                    "Extraction interval: "
                    + intervalMilliseconds
                    + " ms"
            );

            System.out.println(
                    "Total frames saved: "
                    + savedFrameCount
            );

            return savedFrameCount;

        } catch (Exception exception) {

            throw new IllegalStateException(
                    "Frame extraction failed for video: "
                    + videoPath,
                    exception
            );

        } finally {

            if (converter != null) {

                try {
                    converter.close();
                } catch (Exception exception) {
                    System.out.println(
                            "Could not close frame converter."
                    );
                }
            }

            if (grabber != null) {

                try {
                    grabber.stop();
                } catch (Exception exception) {
                    System.out.println(
                            "Could not stop FFmpeg grabber."
                    );
                }

                try {
                    grabber.close();
                } catch (Exception exception) {
                    System.out.println(
                            "Could not close FFmpeg grabber."
                    );
                }
            }
        }
    }

    private static void validateArguments(
            String videoPath,
            String outputFolder,
            long intervalMilliseconds) {

        if (videoPath == null
                || videoPath.isBlank()) {

            throw new IllegalArgumentException(
                    "Video path must not be empty."
            );
        }

        if (outputFolder == null
                || outputFolder.isBlank()) {

            throw new IllegalArgumentException(
                    "Output folder must not be empty."
            );
        }

        if (intervalMilliseconds < 50) {

            throw new IllegalArgumentException(
                    "Frame interval must be at least 50 milliseconds."
            );
        }
    }

    /**
     * Prevents frames from an earlier run being processed again.
     */
    private static void clearOldFrames(
            File folder) {

        File[] existingFrames =
                folder.listFiles(
                        (directory, name) ->
                                name.toLowerCase()
                                        .matches(
                                                "frame_\\d+\\.png"
                                        )
                );

        if (existingFrames == null) {
            return;
        }

        for (File frame : existingFrames) {

            if (!frame.delete()) {

                System.out.println(
                        "Warning: could not delete old frame: "
                        + frame.getAbsolutePath()
                );
            }
        }
    }
}