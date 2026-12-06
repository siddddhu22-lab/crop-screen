package com.cropscreen.offline;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.junit.Test;

public class PhotoQualityAssessorTest {
    @Test
    public void detectsBlurAndDarkExposure() {
        PhotoQualityAssessor.Result result =
                PhotoQualityAssessor.assessGrayscale(new int[100], 10, 10);

        assertTrue(result.blurWarning);
        assertTrue(result.darkWarning);
        assertFalse(result.brightWarning);
    }

    @Test
    public void detectsBrightExposureWithoutDarkWarning() {
        int[] pixels = new int[100];
        Arrays.fill(pixels, 240);

        PhotoQualityAssessor.Result result =
                PhotoQualityAssessor.assessGrayscale(pixels, 10, 10);

        assertFalse(result.darkWarning);
        assertTrue(result.brightWarning);
    }

    @Test
    public void highFrequencyTextureDoesNotTriggerBlurWarning() {
        int[] pixels = new int[100];
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 10; x++) {
                pixels[y * 10 + x] = (x + y) % 2 == 0 ? 0 : 255;
            }
        }

        PhotoQualityAssessor.Result result =
                PhotoQualityAssessor.assessGrayscale(pixels, 10, 10);

        assertFalse(result.blurWarning);
        assertTrue(result.darkWarning);
        assertTrue(result.brightWarning);
    }

    @Test
    public void exposureWarningStartsAtOneQuarterOfPixels() {
        int[] pixels = new int[100];
        Arrays.fill(pixels, 41);
        Arrays.fill(pixels, 0, 25, 40);

        assertTrue(PhotoQualityAssessor.assessGrayscale(pixels, 10, 10).darkWarning);

        Arrays.fill(pixels, 41);
        Arrays.fill(pixels, 0, 24, 40);

        assertFalse(PhotoQualityAssessor.assessGrayscale(pixels, 10, 10).darkWarning);
    }

    @Test
    public void rejectsMismatchedImageDimensions() {
        org.junit.Assert.assertThrows(IllegalArgumentException.class, () ->
                PhotoQualityAssessor.assessGrayscale(new int[9], 3, 4));
    }
}
