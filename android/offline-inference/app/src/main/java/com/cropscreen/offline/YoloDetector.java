package com.cropscreen.offline;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import ai.onnxruntime.NodeInfo;
import ai.onnxruntime.OnnxJavaType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class YoloDetector {
    private final OrtEnvironment environment;
    private final OrtSession session;
    private final String inputName;

    YoloDetector(OrtEnvironment environment, OrtSession session) throws OrtException {
        this.environment = environment;
        this.session = session;
        this.inputName = session.getInputNames().iterator().next();
    }

    List<YoloPostprocessor.Detection> detect(Bitmap source) throws OrtException {
        PreparedImage prepared = prepare(source);
        try (OnnxTensor input = OnnxTensor.createTensor(
                        environment,
                        prepared.tensor,
                        ModelContract.INPUT_SHAPE);
                OrtSession.Result result =
                        session.run(Collections.singletonMap(inputName, input))) {
            Object value = result.get(0).getValue();
            if (!(value instanceof float[][][])) {
                throw new IllegalStateException("The model output is not a float tensor.");
            }
            float[][][] batch = (float[][][]) value;
            if (batch.length != 1) {
                throw new IllegalStateException("The model output batch size is not one.");
            }
            return YoloPostprocessor.decode(
                    batch[0],
                    source.getWidth(),
                    source.getHeight(),
                    prepared.scale,
                    prepared.padLeft,
                    prepared.padTop);
        }
    }

    private static PreparedImage prepare(Bitmap source) {
        int side = ModelContract.INPUT_SIZE;
        float scale = Math.min(
                side / (float) source.getWidth(),
                side / (float) source.getHeight());
        int resizedWidth = (int) Math.rint(source.getWidth() * scale);
        int resizedHeight = (int) Math.rint(source.getHeight() * scale);
        int padLeft = (int) Math.rint((side - resizedWidth) / 2f - 0.1f);
        int padTop = (int) Math.rint((side - resizedHeight) / 2f - 0.1f);

        Bitmap resized = Bitmap.createScaledBitmap(source, resizedWidth, resizedHeight, true);
        Bitmap letterboxed = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(letterboxed);
        canvas.drawColor(Color.rgb(114, 114, 114));
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(resized, padLeft, padTop, paint);
        if (resized != source) {
            resized.recycle();
        }

        int[] pixels = new int[side * side];
        letterboxed.getPixels(pixels, 0, side, 0, 0, side, side);
        letterboxed.recycle();

        int planeSize = side * side;
        FloatBuffer tensor = ByteBuffer
                .allocateDirect(3 * planeSize * Float.BYTES)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        for (int index = 0; index < pixels.length; index++) {
            int pixel = pixels[index];
            tensor.put(index, Color.red(pixel) / 255f);
            tensor.put(planeSize + index, Color.green(pixel) / 255f);
            tensor.put(2 * planeSize + index, Color.blue(pixel) / 255f);
        }
        tensor.position(0);
        return new PreparedImage(tensor, scale, padLeft, padTop);
    }

    static void validateSession(OrtSession session) throws OrtException {
        Map<String, NodeInfo> inputInfo = session.getInputInfo();
        Map<String, NodeInfo> outputInfo = session.getOutputInfo();
        if (inputInfo.size() != 1 || outputInfo.size() != 1) {
            throw new IllegalArgumentException("Expected one model input and one model output.");
        }
        TensorInfo input = (TensorInfo) inputInfo.values().iterator().next().getInfo();
        TensorInfo output = (TensorInfo) outputInfo.values().iterator().next().getInfo();
        if (input.type != OnnxJavaType.FLOAT || output.type != OnnxJavaType.FLOAT) {
            throw new IllegalArgumentException("The model input and output must use float32.");
        }
        ModelContract.validateShapes(input.getShape(), output.getShape());
        String names = session.getMetadata().getCustomMetadata().get("names");
        ModelContract.parseAndValidateNames(names);
    }

    private static final class PreparedImage {
        final FloatBuffer tensor;
        final float scale;
        final int padLeft;
        final int padTop;

        PreparedImage(FloatBuffer tensor, float scale, int padLeft, int padTop) {
            this.tensor = tensor;
            this.scale = scale;
            this.padLeft = padLeft;
            this.padTop = padTop;
        }
    }
}
