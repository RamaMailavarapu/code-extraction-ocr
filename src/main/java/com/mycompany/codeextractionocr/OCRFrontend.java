package com.mycompany.codeextractionocr;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;
import net.sourceforge.tess4j.Tesseract;

public class OCRFrontend extends JFrame {

    private final JTextField inputFileField;
    private final JTextField outputFolderField;
    private final JTextField tessdataField;

    private final JTextField regionXField;
    private final JTextField regionYField;
    private final JTextField regionWidthField;
    private final JTextField regionHeightField;
    private final JTextField duplicateThresholdField;

    private final JComboBox<String> preprocessingCombo;
    private final JComboBox<String> postProcessingCombo;

    private final JTextArea outputArea;
    private final JTextArea logArea;

    private final JButton selectInputButton;
    private final JButton selectOutputButton;
    private final JButton selectTessdataButton;
    private final JButton processButton;
    private final JButton saveButton;
    private final JButton clearButton;

    private final JProgressBar progressBar;
    private final JLabel statusLabel;

    private File selectedInputFile;
    private File selectedOutputFolder;

    private static final String[] IMAGE_EXTENSIONS = {
        "png", "jpg", "jpeg", "bmp", "tif", "tiff"
    };

    private static final String[] VIDEO_EXTENSIONS = {
        "mp4", "mov", "avi", "mkv", "m4v"
    };

    public OCRFrontend() {

        setTitle("Programming Video and Image Code Extractor");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1150, 780));

        inputFileField = new JTextField();
        inputFileField.setEditable(false);

        outputFolderField = new JTextField();
        outputFolderField.setEditable(false);

        Path defaultTessdata =
        Path.of(
                "C:\\Program Files\\Tesseract-OCR\\tessdata"
        );

        tessdataField = new JTextField(
        Files.isDirectory(defaultTessdata)
        ? defaultTessdata.toString()
        : ""
        );


        regionXField = new JTextField("0.0");
        regionYField = new JTextField("0.0");
        regionWidthField = new JTextField("1.0");
        regionHeightField = new JTextField("1.0");


        duplicateThresholdField = new JTextField("0.03");

        preprocessingCombo = new JComboBox<>(
                new String[]{
                    "No preprocessing",
                    "Grayscale + Resize",
                    "Grayscale + Resize + Threshold"
                }
        );
        
        postProcessingCombo = new JComboBox<>(
        new String[]{
            "None",
            "Shell-specific"
        }
        );


        postProcessingCombo.setSelectedItem(
                "Shell-specific"
        );

        outputArea = new JTextArea();
        outputArea.setFont(
                new Font(Font.MONOSPACED, Font.PLAIN, 14)
        );
        outputArea.setTabSize(4);
        outputArea.setLineWrap(false);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(
                new Font(Font.MONOSPACED, Font.PLAIN, 12)
        );
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);

        selectInputButton =
                new JButton("Select Image or Video");

        selectOutputButton =
                new JButton("Select Output Folder");

        selectTessdataButton =
                new JButton("Select Tessdata");

        processButton =
                new JButton("Start Extraction");

        saveButton =
                new JButton("Save Displayed Text");

        clearButton =
                new JButton("Clear");

        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);

        statusLabel = new JLabel("Ready");

        buildInterface();
        registerActions();

        pack();
        setLocationRelativeTo(null);
    }

    private void buildInterface() {

        JPanel configurationPanel =
                new JPanel(new GridBagLayout());

        configurationPanel.setBorder(
                BorderFactory.createTitledBorder(
                        "Input and Configuration"
                )
        );

        GridBagConstraints constraints =
                new GridBagConstraints();

        constraints.insets = new Insets(5, 6, 5, 6);
        constraints.fill = GridBagConstraints.HORIZONTAL;

        addConfigurationRow(
                configurationPanel,
                constraints,
                0,
                "Input file:",
                inputFileField,
                selectInputButton
        );

        addConfigurationRow(
                configurationPanel,
                constraints,
                1,
                "Output folder:",
                outputFolderField,
                selectOutputButton
        );

        addConfigurationRow(
                configurationPanel,
                constraints,
                2,
                "Tesseract tessdata:",
                tessdataField,
                selectTessdataButton
        );

        constraints.gridx = 0;
        constraints.gridy = 3;
        constraints.weightx = 0;
        constraints.gridwidth = 1;

        configurationPanel.add(
                new JLabel("Preprocessing:"),
                constraints
        );

        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.gridwidth = 2;

        configurationPanel.add(
                preprocessingCombo,
                constraints
        );
        
        constraints.gridx = 0;
        constraints.gridy = 4;
        constraints.weightx = 0;
        constraints.gridwidth = 1;

        configurationPanel.add(
                new JLabel("Post-processing:"),
                constraints
        );

        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.gridwidth = 2;

        configurationPanel.add(
                postProcessingCombo,
                constraints
        );

        JPanel regionPanel =
                new JPanel(new FlowLayout(FlowLayout.LEFT));

        regionPanel.setBorder(
                BorderFactory.createTitledBorder(
                        "Code Region (values from 0 to 1)"
                )
        );

        regionPanel.add(new JLabel("X:"));
        regionXField.setPreferredSize(new Dimension(65, 25));
        regionPanel.add(regionXField);

        regionPanel.add(new JLabel("Y:"));
        regionYField.setPreferredSize(new Dimension(65, 25));
        regionPanel.add(regionYField);

        regionPanel.add(new JLabel("Width:"));
        regionWidthField.setPreferredSize(new Dimension(65, 25));
        regionPanel.add(regionWidthField);

        regionPanel.add(new JLabel("Height:"));
        regionHeightField.setPreferredSize(new Dimension(65, 25));
        regionPanel.add(regionHeightField);

        regionPanel.add(
                new JLabel("Duplicate threshold:")
        );

        duplicateThresholdField.setPreferredSize(
                new Dimension(70, 25)
        );

        regionPanel.add(duplicateThresholdField);

        JPanel actionPanel =
                new JPanel(new FlowLayout(FlowLayout.LEFT));

        actionPanel.add(processButton);
        actionPanel.add(saveButton);
        actionPanel.add(clearButton);

        JPanel topPanel = new JPanel(new BorderLayout());

        topPanel.add(
                configurationPanel,
                BorderLayout.NORTH
        );

        topPanel.add(
                regionPanel,
                BorderLayout.CENTER
        );

        topPanel.add(
                actionPanel,
                BorderLayout.SOUTH
        );

        JScrollPane outputScrollPane =
                new JScrollPane(outputArea);

        outputScrollPane.setBorder(
                BorderFactory.createTitledBorder(
                        "Extracted Source Code"
                )
        );

        JScrollPane logScrollPane =
                new JScrollPane(logArea);

        logScrollPane.setBorder(
                BorderFactory.createTitledBorder(
                        "Processing Log"
                )
        );

        JSplitPane splitPane =
                new JSplitPane(
                        JSplitPane.VERTICAL_SPLIT,
                        outputScrollPane,
                        logScrollPane
                );

        splitPane.setResizeWeight(0.68);
        splitPane.setDividerLocation(430);

        JPanel statusPanel =
                new JPanel(new BorderLayout(8, 8));

        statusPanel.setBorder(
                BorderFactory.createEmptyBorder(
                        5, 8, 8, 8
                )
        );

        statusPanel.add(
                statusLabel,
                BorderLayout.WEST
        );

        statusPanel.add(
                progressBar,
                BorderLayout.CENTER
        );

        setLayout(new BorderLayout(8, 8));

        add(topPanel, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);
        add(statusPanel, BorderLayout.SOUTH);
    }

    private void addConfigurationRow(
            JPanel panel,
            GridBagConstraints constraints,
            int row,
            String label,
            JTextField field,
            JButton button) {

        constraints.gridx = 0;
        constraints.gridy = row;
        constraints.weightx = 0;
        constraints.gridwidth = 1;

        panel.add(
                new JLabel(label),
                constraints
        );

        constraints.gridx = 1;
        constraints.weightx = 1;

        panel.add(
                field,
                constraints
        );

        constraints.gridx = 2;
        constraints.weightx = 0;

        panel.add(
                button,
                constraints
        );
    }

    private void registerActions() {

        selectInputButton.addActionListener(
                this::selectInputFile
        );

        selectOutputButton.addActionListener(
                this::selectOutputFolder
        );

        selectTessdataButton.addActionListener(
                this::selectTessdataFolder
        );

        processButton.addActionListener(
                this::startProcessing
        );

        saveButton.addActionListener(
                this::saveDisplayedText
        );

        clearButton.addActionListener(event -> {

            outputArea.setText("");
            logArea.setText("");
            progressBar.setValue(0);
            statusLabel.setText("Ready");
        });
    }

    private void selectInputFile(ActionEvent event) {

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle(
                "Select an image or programming video"
        );

        chooser.setFileSelectionMode(
                JFileChooser.FILES_ONLY
        );

        chooser.addChoosableFileFilter(
                new FileNameExtensionFilter(
                        "Supported images and videos",
                        "png",
                        "jpg",
                        "jpeg",
                        "bmp",
                        "tif",
                        "tiff",
                        "mp4",
                        "mov",
                        "avi",
                        "mkv",
                        "m4v"
                )
        );

        int result =
                chooser.showOpenDialog(this);

        if (result == JFileChooser.APPROVE_OPTION) {

            selectedInputFile =
                    chooser.getSelectedFile();

            inputFileField.setText(
                    selectedInputFile.getAbsolutePath()
            );

            appendLog(
                    "Selected input: "
                    + selectedInputFile.getAbsolutePath()
            );
        }
    }

    private void selectOutputFolder(ActionEvent event) {

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle(
                "Select output folder"
        );

        chooser.setFileSelectionMode(
                JFileChooser.DIRECTORIES_ONLY
        );

        chooser.setAcceptAllFileFilterUsed(false);

        int result =
                chooser.showOpenDialog(this);

        if (result == JFileChooser.APPROVE_OPTION) {

            selectedOutputFolder =
                    chooser.getSelectedFile();

            outputFolderField.setText(
                    selectedOutputFolder
                            .getAbsolutePath()
            );

            appendLog(
                    "Selected output folder: "
                    + selectedOutputFolder
                            .getAbsolutePath()
            );
        }
    }

    private void selectTessdataFolder(ActionEvent event) {

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle(
                "Select Tesseract tessdata folder"
        );

        chooser.setFileSelectionMode(
                JFileChooser.DIRECTORIES_ONLY
        );

        int result =
                chooser.showOpenDialog(this);

        if (result == JFileChooser.APPROVE_OPTION) {

            tessdataField.setText(
                    chooser.getSelectedFile()
                            .getAbsolutePath()
            );
        }
    }

    private void startProcessing(ActionEvent event) {

        try {

            validateConfiguration();

        } catch (IllegalArgumentException exception) {

            showError(exception.getMessage());
            return;
        }

        String extension =
                getFileExtension(
                        selectedInputFile.getName()
                );

        boolean imageInput =
                containsExtension(
                        IMAGE_EXTENSIONS,
                        extension
                );

        boolean videoInput =
                containsExtension(
                        VIDEO_EXTENSIONS,
                        extension
                );

        if (!imageInput && !videoInput) {

            showError(
                    "Unsupported input format: "
                    + extension
            );

            return;
        }

        CodeRegion codeRegion;

        double duplicateThreshold;

        try {

            codeRegion = readCodeRegion();

            duplicateThreshold =
                    Double.parseDouble(
                            duplicateThresholdField
                                    .getText()
                                    .trim()
                    );

            if (duplicateThreshold < 0
                    || duplicateThreshold > 1) {

                throw new IllegalArgumentException(
                        "Duplicate threshold must be between 0 and 1."
                );
            }

        } catch (NumberFormatException exception) {

            showError(
                    "Region values and duplicate threshold "
                    + "must be valid decimal numbers."
            );

            return;

        } catch (IllegalArgumentException exception) {

            showError(exception.getMessage());
            return;
        }

        setControlsEnabled(false);

        outputArea.setText("");
        logArea.setText("");

        progressBar.setValue(0);
        statusLabel.setText("Processing...");

        int selectedPreprocessing =
                preprocessingCombo.getSelectedIndex();
        
        int selectedPostProcessing =
        postProcessingCombo.getSelectedIndex();

        Path inputPath =
                selectedInputFile.toPath();

        Path outputPath =
                selectedOutputFolder.toPath();

        Path tessdataPath =
                Path.of(
                        tessdataField.getText().trim()
                );

        SwingWorker<ProcessingResult, Void> worker =
                new SwingWorker<>() {

            @Override
            protected ProcessingResult doInBackground()
                    throws Exception {

                if (imageInput) {

                    return processImage(
                            inputPath,
                            outputPath,
                            tessdataPath,
                            selectedPreprocessing,
                            selectedPostProcessing,
                            codeRegion
                    );
                }

                return processVideo(
                        inputPath,
                        outputPath,
                        tessdataPath,
                        selectedPreprocessing,
                        selectedPostProcessing,
                        codeRegion,
                        duplicateThreshold
                );
            }

            @Override
            protected void done() {

                try {

                    ProcessingResult result = get();

                    outputArea.setText(
                            result.extractedText()
                    );

                    outputArea.setCaretPosition(0);

                    progressBar.setValue(100);

                    statusLabel.setText(
                            "Completed successfully"
                    );

                    appendLog(
                            "Output directory: "
                            + result.outputFolder()
                    );

                    JOptionPane.showMessageDialog(
                            OCRFrontend.this,
                            "Extraction completed successfully.\n\n"
                            + "Output directory:\n"
                            + result.outputFolder(),
                            "Completed",
                            JOptionPane.INFORMATION_MESSAGE
                    );

                } catch (Exception exception) {

                    statusLabel.setText(
                            "Processing failed"
                    );

                    String message =
                            rootMessage(exception);

                    appendLog(
                            "ERROR: "
                            + message
                    );

                    showError(
                            "Processing failed:\n"
                            + message
                    );

                } finally {

                    setControlsEnabled(true);
                }
            }
        };

        worker.execute();
    }

    private ProcessingResult processImage(
            Path inputImage,
            Path outputRoot,
            Path tessdataPath,
            int preprocessingIndex,
            int postProcessingIndex,
            CodeRegion codeRegion)
            throws Exception {

        Path runFolder =
                createRunFolder(
                        outputRoot,
                        "image"
                );

        Path croppedFolder =
                runFolder.resolve("cropped");

        Path processedFolder =
                runFolder.resolve("processed");

        Path resultsFolder =
                runFolder.resolve("results");

        Files.createDirectories(croppedFolder);
        Files.createDirectories(processedFolder);
        Files.createDirectories(resultsFolder);

        appendLogLater(
                "Reading image: "
                + inputImage
        );

        setProgressLater(10);

        Path croppedImage =
                croppedFolder.resolve(
                        "cropped_input.png"
                );

        cropImage(
                inputImage,
                croppedImage,
                codeRegion
        );

        appendLogLater(
                "Code region saved: "
                + croppedImage
        );

        setProgressLater(30);

        Path imageForOcr =
                prepareImage(
                        croppedImage,
                        processedFolder,
                        preprocessingIndex
                );

        Tesseract tesseract =
                configureTesseract(
                        tessdataPath
                );

        setProgressLater(55);

        String rawText =
                tesseract.doOCR(
                        imageForOcr.toFile()
                );

        setProgressLater(75);

        String cleanedText =
                applyPostProcessing(
                        rawText,
                        postProcessingIndex
            );

        Path rawOutput =
                resultsFolder.resolve(
                        "raw_ocr_output.txt"
                );

        Path cleanedOutput =
                resultsFolder.resolve(
                        "cleaned_code_output.txt"
                );

        Files.writeString(
                rawOutput,
                rawText,
                StandardCharsets.UTF_8
        );

        Files.writeString(
                cleanedOutput,
                cleanedText,
                StandardCharsets.UTF_8
        );

        appendLogLater(
                "Raw OCR output saved: "
                + rawOutput
        );

        appendLogLater(
                "Cleaned output saved: "
                + cleanedOutput
        );

        setProgressLater(95);

        return new ProcessingResult(
                cleanedText,
                runFolder
        );
    }

    private ProcessingResult processVideo(
            Path inputVideo,
            Path outputRoot,
            Path tessdataPath,
            int preprocessingIndex,
            int postProcessingIndex,
            CodeRegion codeRegion,
            double duplicateThreshold)
            throws Exception {

        Path runFolder =
                createRunFolder(
                        outputRoot,
                        "video"
                );

        Path rawFramesFolder =
                runFolder.resolve("raw_frames");

        Path selectedFramesFolder =
                runFolder.resolve("selected_frames");

        Path processedFolder =
                runFolder.resolve("processed");

        Path resultsFolder =
                runFolder.resolve("results");

        Files.createDirectories(rawFramesFolder);
        Files.createDirectories(selectedFramesFolder);
        Files.createDirectories(processedFolder);
        Files.createDirectories(resultsFolder);

        appendLogLater(
                "Extracting frames from video: "
                + inputVideo
        );

        FrameExtractor.extractFrames(
                inputVideo.toString(),
                rawFramesFolder.toString()
        );

        setProgressLater(12);

        StableFrameSelector.SelectionSummary summary =
                StableFrameSelector.select(
                        rawFramesFolder,
                        selectedFramesFolder,
                        codeRegion,
                        duplicateThreshold
                );

        appendLogLater(
                "Extracted frames: "
                + summary.inputFrames()
        );

        appendLogLater(
                "Duplicate frames removed: "
                + summary.duplicateFrames()
        );

        appendLogLater(
                "Stable code frames selected: "
                + summary.selectedFrames().size()
        );
        
        appendLogLater(
                "Blurred or lower-quality frames rejected: "
                + summary.blurredFrames()
        );

        if (summary.selectedFrames().isEmpty()) {

            throw new IOException(
                    "No stable code frames were selected."
            );
        }

        setProgressLater(22);

        List<Path> selectedFrames =
                new ArrayList<>(
                        summary.selectedFrames()
                );

        selectedFrames.sort(
                Comparator.comparingInt(
                        this::getFrameNumber
                )
        );

        Tesseract tesseract =
                configureTesseract(
                        tessdataPath
                );

        List<String> cleanedSnapshots =
                new ArrayList<>();

        StringBuilder combinedRaw =
                new StringBuilder();

        StringBuilder combinedCleaned =
                new StringBuilder();

        for (int index = 0;
                index < selectedFrames.size();
                index++) {

            Path frame =
                    selectedFrames.get(index);

            String frameName =
                    removeExtension(
                            frame.getFileName()
                                    .toString()
                    );

            appendLogLater(
                    "OCR processing "
                    + frameName
                    + " ("
                    + (index + 1)
                    + "/"
                    + selectedFrames.size()
                    + ")"
            );

            Path frameProcessedFolder =
                    processedFolder.resolve(
                            frameName
                    );

            Files.createDirectories(
                    frameProcessedFolder
            );

            Path imageForOcr =
                    prepareImage(
                            frame,
                            frameProcessedFolder,
                            preprocessingIndex
                    );

            String rawText =
                    tesseract.doOCR(
                            imageForOcr.toFile()
                    );

            String cleanedText =
                    applyPostProcessing(
                            rawText,
                            postProcessingIndex
                    );

            cleanedSnapshots.add(
                    cleanedText
            );

            Path rawFrameOutput =
                    resultsFolder.resolve(
                            frameName
                            + "_raw.txt"
                    );

            Path cleanedFrameOutput =
                    resultsFolder.resolve(
                            frameName
                            + "_cleaned.txt"
                    );

            Files.writeString(
                    rawFrameOutput,
                    rawText,
                    StandardCharsets.UTF_8
            );

            Files.writeString(
                    cleanedFrameOutput,
                    cleanedText,
                    StandardCharsets.UTF_8
            );

            combinedRaw
                    .append("\n=================================\n")
                    .append(frameName)
                    .append("\n=================================\n")
                    .append(rawText)
                    .append("\n");

            combinedCleaned
                    .append("\n=================================\n")
                    .append(frameName)
                    .append("\n=================================\n")
                    .append(cleanedText)
                    .append("\n");

            int progress =
                    22
                    + (int) (
                            ((index + 1)
                            / (double) selectedFrames.size())
                            * 65
                    );

            setProgressLater(progress);
        }

        appendLogLater(
                "Merging overlapping OCR snapshots..."
        );

        String reconstructedCode =
                CodeMerger.merge(
                        cleanedSnapshots
                );

        Path combinedRawOutput =
                resultsFolder.resolve(
                        "all_selected_frames_raw.txt"
                );

        Path combinedCleanedOutput =
                resultsFolder.resolve(
                        "all_selected_frames_cleaned.txt"
                );

        Path reconstructedOutput =
                resultsFolder.resolve(
                        "reconstructed_source_code.txt"
                );

        Files.writeString(
                combinedRawOutput,
                combinedRaw.toString(),
                StandardCharsets.UTF_8
        );

        Files.writeString(
                combinedCleanedOutput,
                combinedCleaned.toString(),
                StandardCharsets.UTF_8
        );

        Files.writeString(
                reconstructedOutput,
                reconstructedCode,
                StandardCharsets.UTF_8
        );

        appendLogLater(
                "Combined raw output saved: "
                + combinedRawOutput
        );

        appendLogLater(
                "Combined cleaned output saved: "
                + combinedCleanedOutput
        );

        appendLogLater(
                "Reconstructed source code saved: "
                + reconstructedOutput
        );

        setProgressLater(95);

        return new ProcessingResult(
                reconstructedCode,
                runFolder
        );
    }

    private CodeRegion readCodeRegion() {

        double x =
                Double.parseDouble(
                        regionXField.getText().trim()
                );

        double y =
                Double.parseDouble(
                        regionYField.getText().trim()
                );

        double width =
                Double.parseDouble(
                        regionWidthField.getText().trim()
                );

        double height =
                Double.parseDouble(
                        regionHeightField.getText().trim()
                );

        return new CodeRegion(
                x,
                y,
                width,
                height
        );
    }

    private void cropImage(
            Path input,
            Path output,
            CodeRegion codeRegion)
            throws IOException {

        BufferedImage source =
                ImageIO.read(input.toFile());

        if (source == null) {

            throw new IOException(
                    "The selected image could not be read."
            );
        }

        Rectangle rectangle =
                codeRegion.toRectangle(source);

        BufferedImage cropped =
                source.getSubimage(
                        rectangle.x,
                        rectangle.y,
                        rectangle.width,
                        rectangle.height
                );

        boolean written =
                ImageIO.write(
                        cropped,
                        "png",
                        output.toFile()
                );

        if (!written) {

            throw new IOException(
                    "The cropped image could not be saved."
            );
        }
    }

    private Path prepareImage(
            Path inputImage,
            Path outputFolder,
            int preprocessingIndex)
            throws Exception {

        if (preprocessingIndex == 0) {
            return inputImage;
        }

        if (preprocessingIndex == 1) {

            Path output =
                    outputFolder.resolve(
                            "resize.png"
                    );

            ImagePreprocessor.preprocessResize(
                    inputImage.toString(),
                    output.toString()
            );

            validateGeneratedImage(output);

            return output;
        }

        Path output =
                outputFolder.resolve(
                        "threshold.png"
                );

        ImagePreprocessor.preprocessThreshold(
                inputImage.toString(),
                output.toString()
        );

        validateGeneratedImage(output);

        return output;
    }

    private void validateGeneratedImage(
            Path image)
            throws IOException {

        if (!Files.exists(image)
                || Files.size(image) == 0) {

            throw new IOException(
                    "The preprocessed image was not created: "
                    + image
            );
        }
    }

    private Tesseract configureTesseract(
            Path tessdataPath) {

        Tesseract tesseract =
                new Tesseract();

        tesseract.setDatapath(
                tessdataPath.toString()
        );

        tesseract.setLanguage("eng");

        /*
         * Page segmentation mode 6 assumes one
         * uniform block of text.
         */
        tesseract.setPageSegMode(6);

        return tesseract;
    }

    private String applyPostProcessing(
        String rawText,
        int postProcessingIndex) {

    /*
     * 0 = None
     * 1 = Shell-specific
     */
    if (postProcessingIndex == 1) {

        return CodePostProcessor.process(
                rawText
        );
    }

    return rawText;
    }
    
    private void validateConfiguration() {

        if (selectedInputFile == null) {
            throw new IllegalArgumentException(
                    "Please select an image or video."
            );
        }

        if (!selectedInputFile.isFile()) {
            throw new IllegalArgumentException(
                    "The selected input file does not exist."
            );
        }

        if (selectedOutputFolder == null) {
            throw new IllegalArgumentException(
                    "Please select an output folder."
            );
        }

        if (!selectedOutputFolder.isDirectory()) {
            throw new IllegalArgumentException(
                    "The selected output folder is invalid."
            );
        }

        if (!selectedOutputFolder.canWrite()) {
            throw new IllegalArgumentException(
                    "The selected output folder is not writable."
            );
        }

        String tessdataText =
                tessdataField.getText().trim();

        if (tessdataText.isBlank()) {
            throw new IllegalArgumentException(
                    "Please select the Tesseract tessdata folder."
            );
        }

        Path tessdataPath =
                Path.of(tessdataText);

        if (!Files.isDirectory(tessdataPath)) {
            throw new IllegalArgumentException(
                    "The Tesseract tessdata folder is invalid."
            );
        }

        Path englishData =
                tessdataPath.resolve("eng.traineddata");

        if (!Files.isRegularFile(englishData)) {
            throw new IllegalArgumentException(
                    "eng.traineddata was not found in the selected tessdata folder."
            );
        }
    }

    private Path createRunFolder(
            Path outputRoot,
            String type)
            throws IOException {

        String timestamp =
                LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern(
                                "yyyyMMdd_HHmmss"
                        )
                );

        Path folder =
                outputRoot.resolve(
                        type
                        + "_extraction_"
                        + timestamp
                );

        Files.createDirectories(folder);

        return folder;
    }

    private int getFrameNumber(Path path) {

        String filename =
                removeExtension(
                        path.getFileName()
                                .toString()
                );

        String numericPart =
                filename.replaceAll(
                        "[^0-9]",
                        ""
                );

        if (numericPart.isBlank()) {
            return Integer.MAX_VALUE;
        }

        try {

            return Integer.parseInt(
                    numericPart
            );

        } catch (NumberFormatException exception) {

            return Integer.MAX_VALUE;
        }
    }

    private void saveDisplayedText(
            ActionEvent event) {

        String text =
                outputArea.getText();

        if (text.isBlank()) {

            showError(
                    "There is no extracted text to save."
            );

            return;
        }

        JFileChooser chooser =
                new JFileChooser();

        chooser.setDialogTitle(
                "Save extracted source code"
        );

        chooser.setSelectedFile(
                new File(
                        "extracted_source_code.txt"
                )
        );

        int result =
                chooser.showSaveDialog(this);

        if (result == JFileChooser.APPROVE_OPTION) {

            Path output =
                    chooser.getSelectedFile()
                            .toPath();

            try {

                Files.writeString(
                        output,
                        text,
                        StandardCharsets.UTF_8
                );

                JOptionPane.showMessageDialog(
                        this,
                        "File saved successfully:\n"
                        + output,
                        "Saved",
                        JOptionPane.INFORMATION_MESSAGE
                );

            } catch (IOException exception) {

                showError(
                        "The file could not be saved:\n"
                        + exception.getMessage()
                );
            }
        }
    }

    private void setControlsEnabled(
            boolean enabled) {

        selectInputButton.setEnabled(enabled);
        selectOutputButton.setEnabled(enabled);
        selectTessdataButton.setEnabled(enabled);

        processButton.setEnabled(enabled);
        saveButton.setEnabled(enabled);
        clearButton.setEnabled(enabled);

        preprocessingCombo.setEnabled(enabled);
        postProcessingCombo.setEnabled(enabled);

        regionXField.setEnabled(enabled);
        regionYField.setEnabled(enabled);
        regionWidthField.setEnabled(enabled);
        regionHeightField.setEnabled(enabled);
        duplicateThresholdField.setEnabled(enabled);
    }

    private void setProgressLater(int value) {

        SwingUtilities.invokeLater(
                () -> progressBar.setValue(value)
        );
    }

    private void appendLog(String message) {

        logArea.append(
                message
                + System.lineSeparator()
        );

        logArea.setCaretPosition(
                logArea.getDocument().getLength()
        );
    }

    private void appendLogLater(String message) {

        SwingUtilities.invokeLater(
                () -> appendLog(message)
        );
    }

    private void showError(String message) {

        JOptionPane.showMessageDialog(
                this,
                message,
                "Error",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private String rootMessage(
            Throwable throwable) {

        Throwable current = throwable;

        while (current.getCause() != null) {
            current = current.getCause();
        }

        if (current.getMessage() == null) {

            return current.getClass()
                    .getSimpleName();
        }

        return current.getMessage();
    }

    private String getFileExtension(
            String filename) {

        int dot =
                filename.lastIndexOf('.');

        if (dot < 0
                || dot == filename.length() - 1) {

            return "";
        }

        return filename
                .substring(dot + 1)
                .toLowerCase();
    }

    private String removeExtension(
            String filename) {

        int dot =
                filename.lastIndexOf('.');

        if (dot < 0) {
            return filename;
        }

        return filename.substring(0, dot);
    }

    private boolean containsExtension(
            String[] extensions,
            String extension) {

        for (String value : extensions) {

            if (value.equalsIgnoreCase(extension)) {
                return true;
            }
        }

        return false;
    }

    private record ProcessingResult(
            String extractedText,
            Path outputFolder) {
    }

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {

            try {

                UIManager.setLookAndFeel(
                        UIManager
                                .getSystemLookAndFeelClassName()
                );

            } catch (Exception exception) {

                System.out.println(
                        "System appearance could not be loaded."
                );
            }

            OCRFrontend frontend =
                    new OCRFrontend();

            frontend.setVisible(true);
        });
    }
}