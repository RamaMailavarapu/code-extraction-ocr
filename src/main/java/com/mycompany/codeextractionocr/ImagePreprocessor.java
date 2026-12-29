package com.mycompany.codeextractionocr;

import org.opencv.core.Mat;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;

public class ImagePreprocessor {

    public static void preprocessResize(String inputPath, String outputPath) {

        nu.pattern.OpenCV.loadLocally();

        Mat image = Imgcodecs.imread(inputPath);

        if (image.empty()) {
            System.out.println("Could not read image: " + inputPath);
            return;
        }

        Mat gray = new Mat();
        Imgproc.cvtColor(image, gray, Imgproc.COLOR_BGR2GRAY);

        Mat resized = new Mat();
        Imgproc.resize(gray, resized, new Size(), 2.0, 2.0, Imgproc.INTER_CUBIC);

        Imgcodecs.imwrite(outputPath, resized);

        System.out.println("Saved: " + outputPath);
    }

    public static void preprocessThreshold(String inputPath, String outputPath) {

        nu.pattern.OpenCV.loadLocally();

        Mat image = Imgcodecs.imread(inputPath);

        if (image.empty()) {
            System.out.println("Could not read image: " + inputPath);
            return;
        }

        Mat gray = new Mat();
        Imgproc.cvtColor(image, gray, Imgproc.COLOR_BGR2GRAY);

        Mat resized = new Mat();
        Imgproc.resize(gray, resized, new Size(), 2.0, 2.0, Imgproc.INTER_CUBIC);

        Mat threshold = new Mat();
        Imgproc.threshold(
                resized,
                threshold,
                0,
                255,
                Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU
        );

        Imgcodecs.imwrite(outputPath, threshold);

        System.out.println("Saved: " + outputPath);
    }
}