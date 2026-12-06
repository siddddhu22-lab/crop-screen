package com.cropscreen.offline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class YoloPostprocessor {
    private static final int MAX_DETECTIONS = 300;

    private YoloPostprocessor() {
    }

    static List<Detection> decode(
            float[][] output,
            int imageWidth,
            int imageHeight,
            float scale,
            int padLeft,
            int padTop) {
        if (output.length != 4 + ModelContract.CLASS_COUNT) {
            throw new IllegalArgumentException("Unexpected YOLO channel count.");
        }
        if (imageWidth <= 0 || imageHeight <= 0 || scale <= 0) {
            throw new IllegalArgumentException("Invalid source image geometry.");
        }
        int anchors = output[0].length;
        for (float[] channel : output) {
            if (channel.length != anchors) {
                throw new IllegalArgumentException("YOLO output channels have different lengths.");
            }
        }

        List<Detection> candidates = new ArrayList<>();
        for (int anchor = 0; anchor < anchors; anchor++) {
            int bestClass = -1;
            float bestScore = Float.NEGATIVE_INFINITY;
            for (int classIndex = 0; classIndex < ModelContract.CLASS_COUNT; classIndex++) {
                float score = output[4 + classIndex][anchor];
                if (score > ModelContract.CONFIDENCE_THRESHOLD && score > bestScore) {
                    bestScore = score;
                    bestClass = classIndex;
                }
            }
            if (bestClass < 0) {
                continue;
            }

            float centerX = output[0][anchor];
            float centerY = output[1][anchor];
            float width = output[2][anchor];
            float height = output[3][anchor];
            float left = clamp((centerX - width / 2f - padLeft) / scale, imageWidth);
            float top = clamp((centerY - height / 2f - padTop) / scale, imageHeight);
            float right = clamp((centerX + width / 2f - padLeft) / scale, imageWidth);
            float bottom = clamp((centerY + height / 2f - padTop) / scale, imageHeight);
            if (right > left && bottom > top) {
                candidates.add(new Detection(bestClass, bestScore, left, top, right, bottom));
            }
        }

        candidates.sort(Comparator.comparingDouble((Detection detection) -> detection.score).reversed());
        List<Detection> kept = new ArrayList<>();
        for (Detection candidate : candidates) {
            boolean suppressed = false;
            for (Detection prior : kept) {
                if (prior.classIndex == candidate.classIndex
                        && intersectionOverUnion(prior, candidate) > ModelContract.IOU_THRESHOLD) {
                    suppressed = true;
                    break;
                }
            }
            if (!suppressed) {
                kept.add(candidate);
                if (kept.size() == MAX_DETECTIONS) {
                    break;
                }
            }
        }
        return kept;
    }

    private static float clamp(float value, int upperBound) {
        return Math.max(0, Math.min(value, upperBound));
    }

    private static float intersectionOverUnion(Detection first, Detection second) {
        float intersectionWidth = Math.max(
                0, Math.min(first.right, second.right) - Math.max(first.left, second.left));
        float intersectionHeight = Math.max(
                0, Math.min(first.bottom, second.bottom) - Math.max(first.top, second.top));
        float intersection = intersectionWidth * intersectionHeight;
        float firstArea = (first.right - first.left) * (first.bottom - first.top);
        float secondArea = (second.right - second.left) * (second.bottom - second.top);
        float union = firstArea + secondArea - intersection;
        return union <= 0 ? 0 : intersection / union;
    }

    static final class Detection {
        final int classIndex;
        final float score;
        final float left;
        final float top;
        final float right;
        final float bottom;

        Detection(int classIndex, float score, float left, float top, float right, float bottom) {
            this.classIndex = classIndex;
            this.score = score;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }
    }
}
