package com.cropscreen.offline;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class YoloPostprocessorTest {
    @Test
    public void appliesThresholdAndClassAwareNms() {
        float[][] output = new float[14][3];
        setBox(output, 0, 50, 50, 40, 40, 1, 0.80f);
        setBox(output, 1, 51, 50, 40, 40, 1, 0.70f);
        setBox(output, 2, 50, 50, 40, 40, 2, 0.60f);

        List<YoloPostprocessor.Detection> detections =
                YoloPostprocessor.decode(output, 100, 100, 1, 0, 0);

        assertEquals(2, detections.size());
        assertEquals(1, detections.get(0).classIndex);
        assertEquals(0.80f, detections.get(0).score, 0.0001f);
        assertEquals(2, detections.get(1).classIndex);
    }

    @Test
    public void mapsLetterboxedCoordinatesBackToSourceImage() {
        float[][] output = new float[14][1];
        setBox(output, 0, 320, 320, 200, 200, 1, 0.90f);

        List<YoloPostprocessor.Detection> detections =
                YoloPostprocessor.decode(output, 320, 160, 2, 0, 160);

        assertEquals(1, detections.size());
        assertEquals(110, detections.get(0).left, 0.001f);
        assertEquals(30, detections.get(0).top, 0.001f);
        assertEquals(210, detections.get(0).right, 0.001f);
        assertEquals(130, detections.get(0).bottom, 0.001f);
    }

    @Test
    public void dropsScoresBelowDefaultThreshold() {
        float[][] output = new float[14][1];
        setBox(output, 0, 50, 50, 20, 20, 1, 0.249f);

        assertTrue(YoloPostprocessor.decode(output, 100, 100, 1, 0, 0).isEmpty());
    }

    @Test
    public void excludesScoreExactlyAtDefaultThreshold() {
        float[][] output = new float[14][1];
        setBox(output, 0, 50, 50, 20, 20, 1, 0.25f);

        assertTrue(YoloPostprocessor.decode(output, 100, 100, 1, 0, 0).isEmpty());
    }

    private static void setBox(
            float[][] output,
            int anchor,
            float centerX,
            float centerY,
            float width,
            float height,
            int classIndex,
            float score) {
        output[0][anchor] = centerX;
        output[1][anchor] = centerY;
        output[2][anchor] = width;
        output[3][anchor] = height;
        output[4 + classIndex][anchor] = score;
    }
}
