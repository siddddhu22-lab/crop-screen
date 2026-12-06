package com.cropscreen.offline;

import android.graphics.Bitmap;
import android.graphics.Color;

final class PhotoQualityAssessor {
    private static final int MAX_EDGE = 640;
    private static final int DARK_LEVEL = 40;
    private static final int BRIGHT_LEVEL = 220;
    private static final double BLUR_SCORE_THRESHOLD = 0.03;
    private static final double EXPOSURE_FRACTION_THRESHOLD = 0.25;

    private PhotoQualityAssessor() {
    }

    static Result assess(Bitmap image) {
        int width = image.getWidth();
        int height = image.getHeight();
        double scale = Math.min(1.0, MAX_EDGE / (double) Math.max(width, height));
        int resizedWidth = Math.max(1, (int) Math.rint(width * scale));
        int resizedHeight = Math.max(1, (int) Math.rint(height * scale));
        Bitmap resized = Bitmap.createScaledBitmap(image, resizedWidth, resizedHeight, true);
        int[] pixels = new int[resizedWidth * resizedHeight];
        resized.getPixels(pixels, 0, resizedWidth, 0, 0, resizedWidth, resizedHeight);
        if (resized != image) {
            resized.recycle();
        }

        int[] grayscale = new int[pixels.length];
        for (int index = 0; index < pixels.length; index++) {
            int pixel = pixels[index];
            grayscale[index] = (int) Math.round(
                    0.299 * Color.red(pixel)
                            + 0.587 * Color.green(pixel)
                            + 0.114 * Color.blue(pixel));
        }
        return assessGrayscale(grayscale, resizedWidth, resizedHeight);
    }

    static Result assessGrayscale(int[] grayscale, int width, int height) {
        if (width <= 0 || height <= 0 || grayscale.length != width * height) {
            throw new IllegalArgumentException("Invalid grayscale image dimensions.");
        }

        double sum = 0;
        double sumSquares = 0;
        int darkPixels = 0;
        int brightPixels = 0;
        for (int value : grayscale) {
            sum += value;
            sumSquares += (double) value * value;
            if (value <= DARK_LEVEL) {
                darkPixels++;
            }
            if (value >= BRIGHT_LEVEL) {
                brightPixels++;
            }
        }
        double pixelCount = grayscale.length;
        double mean = sum / pixelCount;
        double grayVariance = Math.max(0, sumSquares / pixelCount - mean * mean);
        double laplacianSum = 0;
        double laplacianSquares = 0;
        for (int y = 0; y < height; y++) {
            int above = reflected(y - 1, height) * width;
            int below = reflected(y + 1, height) * width;
            int row = y * width;
            for (int x = 0; x < width; x++) {
                int left = reflected(x - 1, width);
                int right = reflected(x + 1, width);
                int centerValue = grayscale[row + x];
                int laplacian = grayscale[above + x]
                        + grayscale[below + x]
                        + grayscale[row + left]
                        + grayscale[row + right]
                        - 4 * centerValue;
                laplacianSum += laplacian;
                laplacianSquares += (double) laplacian * laplacian;
            }
        }
        double laplacianMean = laplacianSum / pixelCount;
        double laplacianVariance = Math.max(
                0, laplacianSquares / pixelCount - laplacianMean * laplacianMean);
        double blurScore = laplacianVariance / Math.max(grayVariance, 1.0);
        double darkFraction = darkPixels / pixelCount;
        double brightFraction = brightPixels / pixelCount;
        return new Result(
                blurScore,
                darkFraction,
                brightFraction,
                blurScore < BLUR_SCORE_THRESHOLD,
                darkFraction >= EXPOSURE_FRACTION_THRESHOLD,
                brightFraction >= EXPOSURE_FRACTION_THRESHOLD);
    }

    private static int reflected(int index, int length) {
        if (length <= 1) {
            return 0;
        }
        if (index < 0) {
            return -index;
        }
        if (index >= length) {
            return 2 * length - index - 2;
        }
        return index;
    }

    static final class Result {
        final double blurScore;
        final double darkFraction;
        final double brightFraction;
        final boolean blurWarning;
        final boolean darkWarning;
        final boolean brightWarning;

        Result(
                double blurScore,
                double darkFraction,
                double brightFraction,
                boolean blurWarning,
                boolean darkWarning,
                boolean brightWarning) {
            this.blurScore = blurScore;
            this.darkFraction = darkFraction;
            this.brightFraction = brightFraction;
            this.blurWarning = blurWarning;
            this.darkWarning = darkWarning;
            this.brightWarning = brightWarning;
        }

        boolean hasWarnings() {
            return blurWarning || darkWarning || brightWarning;
        }
    }
}
