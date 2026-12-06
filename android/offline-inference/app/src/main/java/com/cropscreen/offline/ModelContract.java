package com.cropscreen.offline;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ModelContract {
    static final int INPUT_SIZE = 640;
    static final int CLASS_COUNT = 10;
    static final int ANCHOR_COUNT = 8400;
    static final float CONFIDENCE_THRESHOLD = 0.25f;
    static final float IOU_THRESHOLD = 0.70f;
    static final long[] INPUT_SHAPE = {1, 3, INPUT_SIZE, INPUT_SIZE};
    static final long[] OUTPUT_SHAPE = {1, 4 + CLASS_COUNT, ANCHOR_COUNT};
    static final List<String> CLASS_NAMES = Arrays.asList(
            "healthy",
            "early_blight",
            "late_blight",
            "leaf_mold",
            "bacterial_spot",
            "septoria_leaf_spot",
            "target_spot",
            "tomato_mosaic_virus",
            "yellow_leaf_curl_virus",
            "spider_mites");

    private static final Pattern NAME_ENTRY =
            Pattern.compile("(?:^|[,{])\\s*['\"]?(\\d+)['\"]?\\s*:\\s*['\"]([^'\"]+)['\"]");

    private ModelContract() {
    }

    static void validateShapes(long[] inputShape, long[] outputShape) {
        if (!Arrays.equals(INPUT_SHAPE, inputShape)) {
            throw new IllegalArgumentException(
                    "Expected float input shape [1,3,640,640], found "
                            + Arrays.toString(inputShape));
        }
        if (!Arrays.equals(OUTPUT_SHAPE, outputShape)) {
            throw new IllegalArgumentException(
                    "Expected float output shape [1,14,8400], found "
                            + Arrays.toString(outputShape));
        }
    }

    static List<String> parseAndValidateNames(String namesMetadata) {
        if (namesMetadata == null || namesMetadata.isEmpty()) {
            throw new IllegalArgumentException("The model is missing class-name metadata.");
        }

        String[] parsed = new String[CLASS_COUNT];
        Matcher matcher = NAME_ENTRY.matcher(namesMetadata);
        while (matcher.find()) {
            int index;
            try {
                index = Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException exception) {
                continue;
            }
            if (index < 0 || index >= parsed.length) {
                throw new IllegalArgumentException(
                        "The model contains an unexpected class index " + index + ".");
            }
            if (parsed[index] != null) {
                throw new IllegalArgumentException(
                        "The model repeats class index " + index + " in its metadata.");
            }
            parsed[index] = matcher.group(2);
        }

        List<String> ordered = new ArrayList<>(CLASS_COUNT);
        for (int index = 0; index < parsed.length; index++) {
            if (parsed[index] == null) {
                throw new IllegalArgumentException(
                        "The model class-name metadata is incomplete at index " + index + ".");
            }
            ordered.add(parsed[index]);
        }
        if (!CLASS_NAMES.equals(ordered)) {
            throw new IllegalArgumentException(
                    "The model class order does not match CropScreen's ten-label mapping.");
        }
        return ordered;
    }
}
