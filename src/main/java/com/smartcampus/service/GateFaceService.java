package com.smartcampus.service;

import nu.pattern.OpenCV;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.objdetect.FaceDetectorYN;
import org.opencv.objdetect.FaceRecognizerSF;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class GateFaceService {
    private static final GateFaceService INSTANCE = new GateFaceService();
    private FaceDetectorYN detector;
    private FaceRecognizerSF recognizer;

    private GateFaceService() {
    }

    public static GateFaceService instance() {
        return INSTANCE;
    }

    public synchronized String readiness() {
        try {
            loadModels();
            return "YuNet and SFace are ready.";
        } catch (FaceException error) {
            return error.getMessage();
        }
    }

    public synchronized float[] embedding(byte[] encodedImage) throws FaceException {
        if (encodedImage == null || encodedImage.length == 0 || encodedImage.length > 3_000_000) {
            throw new FaceException("Capture a JPEG or PNG image smaller than 3 MB.");
        }
        loadModels();

        MatOfByte encoded = new MatOfByte(encodedImage);
        Mat image = Imgcodecs.imdecode(encoded, Imgcodecs.IMREAD_COLOR);
        Mat faces = new Mat();
        Mat aligned = new Mat();
        Mat feature = new Mat();
        try {
            if (image.empty() || image.cols() < 320 || image.rows() < 240
                    || (long) image.cols() * image.rows() > 10_000_000L) {
                throw new FaceException("Use a clear camera image at least 320 by 240 pixels.");
            }
            detector.setInputSize(new Size(image.cols(), image.rows()));
            detector.detect(image, faces);
            if (faces.rows() == 0) {
                throw new FaceException("No face was detected. Center one face and try again.");
            }
            if (faces.rows() != 1) {
                throw new FaceException("More than one face was detected. Only one person may be in view.");
            }

            Mat face = faces.row(0);
            try {
                float[] detection = new float[(int) face.total()];
                face.get(0, 0, detection);
                if (detection.length < 15 || detection[14] < 0.9f
                        || detection[2] < 120 || detection[3] < 120) {
                    throw new FaceException("Face is too small or unclear. Move closer and improve the lighting.");
                }
                recognizer.alignCrop(image, face, aligned);
                recognizer.feature(aligned, feature);
                float[] embedding = new float[(int) feature.total()];
                feature.get(0, 0, embedding);
                if (embedding.length < 32) {
                    throw new FaceException("The face embedding could not be generated.");
                }
                return embedding;
            } finally {
                face.release();
            }
        } finally {
            encoded.release();
            image.release();
            faces.release();
            aligned.release();
            feature.release();
        }
    }

    public synchronized double cosineSimilarity(float[] left, float[] right) throws FaceException {
        if (left == null || right == null || left.length != right.length || left.length < 32) {
            throw new FaceException("Stored face template is invalid or incompatible with this model.");
        }
        loadModels();
        Mat leftMat = new Mat(1, left.length, CvType.CV_32FC1);
        Mat rightMat = new Mat(1, right.length, CvType.CV_32FC1);
        try {
            leftMat.put(0, 0, left);
            rightMat.put(0, 0, right);
            return recognizer.match(leftMat, rightMat, FaceRecognizerSF.FR_COSINE);
        } finally {
            leftMat.release();
            rightMat.release();
        }
    }

    private void loadModels() throws FaceException {
        if (detector != null && recognizer != null) {
            return;
        }
        Path detectorPath = modelPath("SMARTCAMPUS_YUNET_MODEL", "face_detection_yunet_2023mar.onnx");
        Path recognizerPath = modelPath("SMARTCAMPUS_SFACE_MODEL", "face_recognition_sface_2021dec.onnx");
        if (!Files.isRegularFile(detectorPath) || !Files.isRegularFile(recognizerPath)) {
            throw new FaceException("Face models are missing. See the SMART AI GATE ENTRY setup instructions.");
        }
        try {
            OpenCV.loadLocally();
            FaceDetectorYN loadedDetector = FaceDetectorYN.create(
                    detectorPath.toString(), "", new Size(320, 320), 0.9f, 0.3f, 5000);
            FaceRecognizerSF loadedRecognizer = FaceRecognizerSF.create(recognizerPath.toString(), "");
            if (loadedDetector == null || loadedRecognizer == null) {
                throw new FaceException("OpenCV could not initialize the configured YuNet/SFace models.");
            }
            detector = loadedDetector;
            recognizer = loadedRecognizer;
        } catch (FaceException error) {
            throw error;
        } catch (LinkageError error) {
            throw new FaceException("The OpenCV native runtime is unavailable for this operating system.");
        } catch (RuntimeException error) {
            throw new FaceException("OpenCV could not load the face models. Check model files and Java/OpenCV compatibility.");
        }
    }

    private static Path modelPath(String environmentVariable, String defaultName) {
        String configuredPath = System.getenv(environmentVariable);
        return configuredPath == null || configuredPath.isBlank()
                ? Paths.get("models", "gate", defaultName)
                : Paths.get(configuredPath);
    }

    public static final class FaceException extends Exception {
        public FaceException(String message) {
            super(message);
        }
    }
}
