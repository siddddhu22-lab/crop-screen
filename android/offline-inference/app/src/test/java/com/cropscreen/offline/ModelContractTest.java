package com.cropscreen.offline;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class ModelContractTest {
    @Test
    public void acceptsExpectedTensorShapes() {
        ModelContract.validateShapes(
                new long[]{1, 3, 640, 640},
                new long[]{1, 14, 8400});
    }

    @Test
    public void rejectsUnexpectedTensorShapes() {
        assertThrows(IllegalArgumentException.class, () ->
                ModelContract.validateShapes(
                        new long[]{1, 640, 640, 3},
                        new long[]{1, 14, 8400}));
    }

    @Test
    public void validatesClassOrderFromModelMetadata() {
        assertEquals(
                ModelContract.CLASS_NAMES,
                ModelContract.parseAndValidateNames(
                        "{0: 'healthy', 1: 'early_blight', 2: 'late_blight', "
                                + "3: 'leaf_mold', 4: 'bacterial_spot', "
                                + "5: 'septoria_leaf_spot', 6: 'target_spot', "
                                + "7: 'tomato_mosaic_virus', 8: 'yellow_leaf_curl_virus', "
                                + "9: 'spider_mites'}"));
    }

    @Test
    public void rejectsClassOrderMismatch() {
        assertThrows(IllegalArgumentException.class, () ->
                ModelContract.parseAndValidateNames(
                        "{0: 'early_blight', 1: 'healthy', 2: 'late_blight', "
                                + "3: 'leaf_mold', 4: 'bacterial_spot', "
                                + "5: 'septoria_leaf_spot', 6: 'target_spot', "
                                + "7: 'tomato_mosaic_virus', 8: 'yellow_leaf_curl_virus', "
                                + "9: 'spider_mites'}"));
    }

    @Test
    public void rejectsUnexpectedClassIndices() {
        assertThrows(IllegalArgumentException.class, () ->
                ModelContract.parseAndValidateNames(
                        "{0: 'healthy', 1: 'early_blight', 2: 'late_blight', "
                                + "3: 'leaf_mold', 4: 'bacterial_spot', "
                                + "5: 'septoria_leaf_spot', 6: 'target_spot', "
                                + "7: 'tomato_mosaic_virus', 8: 'yellow_leaf_curl_virus', "
                                + "9: 'spider_mites', 10: 'unknown'}"));
    }
}
