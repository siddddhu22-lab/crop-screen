package com.cropscreen.offline;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.FileProvider;
import androidx.exifinterface.media.ExifInterface;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final int REQUEST_GALLERY = 10;
    private static final int REQUEST_CAMERA = 11;
    private static final int REQUEST_MODEL = 12;
    private static final long MAX_MODEL_BYTES = 512L * 1024L * 1024L;
    private static final int BACKGROUND = Color.rgb(247, 245, 239);
    private static final int GREEN = Color.rgb(46, 125, 50);
    private static final int INK = Color.rgb(33, 48, 36);

    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private OrtEnvironment environment;
    private volatile OrtSession session;
    private File modelFile;
    private JSONObject labels;
    private JSONObject managementCards;
    private JSONArray schemes;
    private Bitmap selectedBitmap;
    private Uri pendingCameraUri;
    private boolean english;
    private boolean hasResult;
    private boolean qualityAccepted;
    private boolean qualityUnavailable;
    private boolean qualityCheckRunning;
    private boolean modelImporting;
    private PhotoQualityAssessor.Result photoQuality;
    private List<YoloPostprocessor.Detection> lastDetections;
    private AlertDialog qualityDialog;
    private ImageView preview;
    private TextView statusView;
    private TextView resultView;
    private TextView guidanceView;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        environment = OrtEnvironment.getEnvironment();
        modelFile = new File(getFilesDir(), "user-model.onnx");
        try {
            loadLocalContent();
        } catch (IOException | JSONException exception) {
            showFatalContentError(exception);
            return;
        }
        buildScreen();
        loadSavedModel();
    }

    @Override
    protected void onDestroy() {
        worker.execute(() -> {
            OrtSession current = session;
            session = null;
            if (current != null) {
                try {
                    current.close();
                } catch (OrtException exception) {
                    android.util.Log.e("CropScreen", "Could not close ONNX session", exception);
                }
            }
        });
        worker.shutdown();
        super.onDestroy();
    }

    private void loadLocalContent() throws IOException, JSONException {
        labels = new JSONObject(readAsset("labels_mr.json"));
        managementCards = new JSONObject(readAsset("management_cards.json"));
        schemes = new JSONArray(readAsset("maharashtra_schemes.json"));
    }

    private String readAsset(String name) throws IOException {
        try (InputStream input = getAssets().open(name)) {
            byte[] buffer = new byte[8192];
            StringBuilder contents = new StringBuilder();
            int count;
            while ((count = input.read(buffer)) != -1) {
                contents.append(new String(buffer, 0, count, java.nio.charset.StandardCharsets.UTF_8));
            }
            return contents.toString();
        }
    }

    private void buildScreen() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(30));
        content.setBackgroundColor(BACKGROUND);
        scrollView.addView(content);
        setContentView(scrollView);

        addText("CropScreen", 28, true, INK, 0, 0, 0, 3);
        addButton(english ? "मराठी" : "English", this::toggleLanguage);
        addText("टोमॅटो पान तपासणी  ·  Tomato leaf screening", 16, true, GREEN, 0, 0, 0, 12);
        addText(
                "फोटो या फोनवरच तपासला जातो. इंटरनेट किंवा लॅपटॉपची गरज नाही.",
                15,
                false,
                INK,
                0,
                0,
                0,
                3);
        addText(
                "The photo is screened on this phone; no internet or laptop is required.",
                13,
                false,
                INK,
                0,
                0,
                0,
                14);

        addSectionTitle("१ · अधिकृत मॉडेल आयात करा", "1 · Import an authorized model");
        addText(
                "फक्त वापरण्याचा अधिकार असलेले CropScreen-सुसंगत ONNX मॉडेल निवडा. मॉडेल फोनच्या खाजगी संचयात राहते.",
                14,
                false,
                INK,
                0,
                0,
                0,
                4);
        addButton("ONNX मॉडेल निवडा  ·  Choose ONNX model", this::chooseModel);

        addSectionTitle("२ · टोमॅटोच्या पानाचा फोटो", "2 · Choose a tomato-leaf photo");
        LinearLayout photoActions = new LinearLayout(this);
        photoActions.setOrientation(LinearLayout.HORIZONTAL);
        Button galleryButton = button("गॅलरी  ·  Gallery", this::chooseGallery);
        Button cameraButton = button("कॅमेरा  ·  Camera", this::capturePhoto);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(52), 1f);
        half.rightMargin = dp(6);
        photoActions.addView(galleryButton, half);
        LinearLayout.LayoutParams otherHalf = new LinearLayout.LayoutParams(0, dp(52), 1f);
        otherHalf.leftMargin = dp(6);
        photoActions.addView(cameraButton, otherHalf);
        content.addView(photoActions, matchWrap());

        preview = new ImageView(this);
        preview.setBackgroundColor(Color.rgb(232, 233, 222));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(260));
        previewParams.topMargin = dp(12);
        content.addView(preview, previewParams);
        addText(
                "फोटो निवडल्यावर आधीचा निकाल साफ होईल.",
                12,
                false,
                Color.DKGRAY,
                0,
                4,
                0,
                10);

        addButton("फोनवर तपासा  ·  Screen on this phone", this::screenPhoto);
        statusView = addText(
                "सुरू करण्यासाठी अधिकृत मॉडेल आणि फोटो निवडा.",
                14,
                false,
                GREEN,
                0,
                12,
                0,
                8);
        resultView = addText("", 19, true, INK, 0, 4, 0, 4);
        guidanceView = addText("", 14, false, INK, 0, 0, 0, 18);

        addSectionTitle("महाराष्ट्र योजना", "Maharashtra schemes");
        addText(
                "सारांश ऑफलाइन उपलब्ध आहे. अधिकृत पान उघडण्यासाठी इंटरनेट लागू शकते; पात्रता किंवा अनुदानाची हमी दिलेली नाही.",
                13,
                false,
                INK,
                0,
                0,
                0,
                8);
        addSchemeCards();

        addText(
                "महत्त्वाचे: हा AI-आधारित संभाव्य संकेत आहे, पुष्टी केलेले निदान नाही. कृतीपूर्वी कृषी तज्ज्ञांकडून खात्री करा. मॉडेलचा विश्वास-गुण निदानाची शक्यता दर्शवत नाही.",
                13,
                true,
                Color.rgb(105, 61, 20),
                0,
                18,
                0,
                0);

        if (selectedBitmap != null) {
            preview.setImageBitmap(selectedBitmap);
        }
        if (hasResult) {
            showDetections(lastDetections);
        } else if ((photoQuality != null || qualityUnavailable) && !qualityAccepted) {
            showQualityPrompt();
        }
    }

    private void addSectionTitle(String marathi, String english) {
        addText(marathi, 17, true, INK, 0, 14, 0, 1);
        addText(english, 12, false, Color.DKGRAY, 0, 0, 0, 8);
    }

    private TextView addText(
            String text,
            int sizeSp,
            boolean bold,
            int color,
            int left,
            int top,
            int right,
            int bottom) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setGravity(Gravity.START);
        if (bold) {
            view.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        LinearLayout.LayoutParams params = matchWrap();
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        content.addView(view, params);
        return view;
    }

    private void addButton(String text, Runnable action) {
        content.addView(button(text, action), matchWrap());
    }

    private Button button(String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GREEN));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private void addSchemeCards() {
        for (int index = 0; index < schemes.length(); index++) {
            JSONObject scheme = schemes.optJSONObject(index);
            if (scheme == null) {
                continue;
            }
            String title = text(
                    scheme.optString("title_mr"),
                    scheme.optString("title_en"));
            String summary = text(
                    scheme.optString("summary_mr"),
                    scheme.optString("summary_en"));
            addText(title, 15, true, INK, 0, 10, 0, 4);
            addText(summary, 13, false, INK, 0, 0, 0, 2);
            addText(
                    text("पुनरावलोकन तारीख: ", "Reviewed: ") + scheme.optString("review_date"),
                    11,
                    false,
                    Color.DKGRAY,
                    0,
                    0,
                    0,
                    4);
            String url = scheme.optString("source_url");
            addButton(text("अधिकृत MahaDBT पान उघडा", "Open official MahaDBT page"),
                    () -> openOfficialPage(url));
        }
    }

    private void toggleLanguage() {
        english = !english;
        if (qualityDialog != null) {
            qualityDialog.dismiss();
            qualityDialog = null;
        }
        buildScreen();
    }

    private String text(String marathi, String englishText) {
        return english ? englishText : marathi;
    }

    private void openOfficialPage(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException exception) {
            setStatus("या फोनवर वेब ब्राउझर उपलब्ध नाही. / No browser is available.");
        }
    }

    private void chooseGallery() {
        clearSelectedPhoto();
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_GALLERY);
    }

    private void capturePhoto() {
        clearSelectedPhoto();
        try {
            File cameraDirectory = new File(getCacheDir(), "camera");
            if (!cameraDirectory.exists() && !cameraDirectory.mkdirs()) {
                throw new IOException("Unable to create the private camera cache.");
            }
            File photo = File.createTempFile("cropscreen_", ".jpg", cameraDirectory);
            pendingCameraUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".files", photo);
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_CAMERA);
        } catch (IOException | ActivityNotFoundException exception) {
            setStatus("कॅमेरा सुरू झाला नाही: " + exception.getMessage());
        }
    }

    private void chooseModel() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQUEST_MODEL);
    }

    private void clearSelectedPhoto() {
        selectedBitmap = null;
        photoQuality = null;
        qualityAccepted = false;
        qualityUnavailable = false;
        qualityCheckRunning = false;
        hasResult = false;
        lastDetections = null;
        preview.setImageDrawable(null);
        resultView.setText("");
        guidanceView.setText("");
        setStatus(text("नवीन फोटो निवडा.", "Select a new photo."));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) {
            if (requestCode == REQUEST_CAMERA || requestCode == REQUEST_GALLERY) {
                setStatus("फोटो निवड रद्द झाली. / Photo selection was cancelled.");
            }
            return;
        }
        if (requestCode == REQUEST_GALLERY && data != null && data.getData() != null) {
            loadSelectedPhoto(data.getData());
        } else if (requestCode == REQUEST_CAMERA && pendingCameraUri != null) {
            loadSelectedPhoto(pendingCameraUri);
        } else if (requestCode == REQUEST_MODEL && data != null && data.getData() != null) {
            importModel(data.getData());
        }
    }

    private void loadSelectedPhoto(Uri uri) {
        try {
            Bitmap bitmap = decodeOrientedBitmap(uri);
            if (bitmap == null) {
                throw new IOException("The selected file is not a readable image.");
            }
            selectedBitmap = bitmap;
            photoQuality = null;
            qualityAccepted = false;
            qualityUnavailable = false;
            hasResult = false;
            lastDetections = null;
            preview.setImageBitmap(bitmap);
            resultView.setText("");
            guidanceView.setText("");
            setStatus(text(
                    "फोटो तयार आहे. तपासणीसाठी बटण दाबा.",
                    "Photo ready; tap Screen."));
        } catch (IOException | SecurityException exception) {
            selectedBitmap = null;
            photoQuality = null;
            qualityAccepted = false;
            qualityUnavailable = false;
            hasResult = false;
            lastDetections = null;
            preview.setImageDrawable(null);
            resultView.setText("");
            guidanceView.setText("");
            setStatus("फोटो वाचता आला नाही: " + exception.getMessage());
        }
    }

    private Bitmap decodeOrientedBitmap(Uri uri) throws IOException {
        Bitmap decoded;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("No data was returned for the selected photo.");
            }
            decoded = BitmapFactory.decodeStream(input);
        }
        if (decoded == null) {
            return null;
        }

        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input != null) {
                orientation = new ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            }
        }
        Matrix transform = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                transform.setScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                transform.setRotate(180);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                transform.setScale(1, -1);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                transform.setRotate(90);
                transform.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                transform.setRotate(90);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                transform.setRotate(270);
                transform.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                transform.setRotate(270);
                break;
            default:
                return decoded;
        }
        Bitmap oriented = Bitmap.createBitmap(
                decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), transform, true);
        if (oriented != decoded) {
            decoded.recycle();
        }
        return oriented;
    }

    private void screenPhoto() {
        Bitmap photo = selectedBitmap;
        if (photo == null) {
            setStatus(text("आधी फोटो निवडा.", "Select a photo first."));
            return;
        }
        if (modelImporting) {
            setStatus(text(
                    "मॉडेल तपासणी पूर्ण होईपर्यंत थांबा.",
                    "Wait for model validation to finish."));
            return;
        }
        if (qualityAccepted) {
            runInference(photo);
            return;
        }
        if (qualityCheckRunning) {
            return;
        }
        if (photoQuality != null || qualityUnavailable) {
            showQualityPrompt();
            return;
        }

        resultView.setText("");
        guidanceView.setText("");
        qualityCheckRunning = true;
        setStatus(text("फोटोची गुणवत्ता तपासत आहे…", "Checking photo quality…"));
        worker.execute(() -> {
            try {
                PhotoQualityAssessor.Result quality = PhotoQualityAssessor.assess(photo);
                runOnUiThread(() -> {
                    qualityCheckRunning = false;
                    if (selectedBitmap != photo) {
                        return;
                    }
                    photoQuality = quality;
                    if (quality.hasWarnings()) {
                        showQualityPrompt();
                    } else {
                        qualityAccepted = true;
                        runInference(photo);
                    }
                });
            } catch (Exception exception) {
                runOnUiThread(() -> {
                    qualityCheckRunning = false;
                    if (selectedBitmap != photo) {
                        return;
                    }
                    qualityUnavailable = true;
                    showQualityPrompt();
                });
            }
        });
    }

    private void showQualityPrompt() {
        if (qualityDialog != null && qualityDialog.isShowing()) {
            return;
        }
        Bitmap photo = selectedBitmap;
        if (photo == null) {
            return;
        }
        String title = text("फोटोची गुणवत्ता सूचना", "Photo quality hint");
        String message;
        String continueLabel;
        if (qualityUnavailable) {
            message = text(
                    "फोटोची गुणवत्ता तपासता आली नाही. तुम्ही तपासणीशिवाय पुढे जाऊ शकता.",
                    "Photo quality could not be checked. You can continue without this check.");
            continueLabel = text("तपासणीशिवाय पुढे जा", "Continue without quality check");
        } else {
            StringBuilder advice = new StringBuilder();
            if (photoQuality.blurWarning) {
                advice.append(text(
                        "फोटो धूसर दिसतो: फोन स्थिर ठेवा आणि पानावर फोकस करून पुन्हा घ्या",
                        "The photo looks blurry: hold the phone steady, focus on the leaf, and retake"));
            }
            if (photoQuality.darkWarning) {
                appendAdvice(advice, text(
                        "फोटो खूप गडद दिसतो: उजेडात पुन्हा घ्या",
                        "The photo looks too dark: retake it in brighter light"));
            }
            if (photoQuality.brightWarning) {
                appendAdvice(advice, text(
                        "फोटो खूप उजळ दिसतो: थेट उन्हाऐवजी मऊ सावलीतील उजेड वापरा",
                        "The photo looks overexposed: use soft shade instead of direct sun"));
            }
            message = advice.toString();
            continueLabel = text("हाच फोटो वापरा", "Continue with this photo");
        }

        qualityDialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(
                        text("दुसरा फोटो निवडा", "Choose another photo"),
                        (dialog, which) -> clearSelectedPhoto())
                .setPositiveButton(continueLabel, (dialog, which) -> {
                    qualityAccepted = true;
                    runInference(photo);
                })
                .create();
        qualityDialog.setOnDismissListener(dialog -> qualityDialog = null);
        qualityDialog.show();
    }

    private static void appendAdvice(StringBuilder advice, String item) {
        if (advice.length() > 0) {
            advice.append(".\n");
        }
        advice.append(item);
    }

    private void runInference(Bitmap photo) {
        if (photo != selectedBitmap) {
            return;
        }
        OrtSession activeSession = session;
        if (activeSession == null) {
            setStatus(text(
                    "आधी अधिकृत व सुसंगत ONNX मॉडेल आयात करा.",
                    "Import a compatible authorized ONNX model first."));
            return;
        }
        resultView.setText("");
        guidanceView.setText("");
        setStatus(text("या फोनवर तपासत आहे…", "Screening on this phone…"));
        worker.execute(() -> {
            try {
                List<YoloPostprocessor.Detection> detections =
                        new YoloDetector(environment, activeSession).detect(photo);
                runOnUiThread(() -> {
                    if (selectedBitmap == photo) {
                        showDetections(detections);
                    }
                });
            } catch (Exception exception) {
                runOnUiThread(() -> {
                    if (selectedBitmap == photo) {
                        setStatus(text("तपासणी अयशस्वी: ", "Screening failed: ")
                                + exception.getMessage());
                    }
                });
            }
        });
    }

    private void showDetections(List<YoloPostprocessor.Detection> detections) {
        lastDetections = detections;
        hasResult = true;
        if (detections.isEmpty()) {
            resultView.setText(english
                    ? R.string.inconclusive_result_en
                    : R.string.inconclusive_result_mr);
            guidanceView.setText(english
                    ? R.string.inconclusive_guidance_en
                    : R.string.inconclusive_guidance_mr);
            setStatus(text("तपासणी पूर्ण झाली.", "Screening complete."));
            return;
        }

        YoloPostprocessor.Detection finding = detections.get(0);
        String className = ModelContract.CLASS_NAMES.get(finding.classIndex);
        JSONObject label = labels.optJSONObject(className);
        String marathi = label == null ? className : label.optString("mr_label", className);
        String english = label == null ? className : label.optString("en_label", className);
        resultView.setText(String.format(
                Locale.US,
                getString(this.english
                        ? R.string.possible_result_en
                        : R.string.possible_result_mr),
                this.english ? english : marathi,
                finding.score));
        guidanceView.setText(buildGuidance(className, label));
        setStatus(text(
                "ही संभाव्य सूचना आहे; पुष्टी केलेले निदान नाही.",
                "Possible finding, not a confirmed diagnosis."));
    }

    private String buildGuidance(String className, JSONObject label) {
        StringBuilder guidance = new StringBuilder();
        if (label != null) {
            appendLocalized(
                    guidance, label.optString("mr_description"), label.optString("en_description"));
            appendLocalized(
                    guidance, label.optString("mr_next_step"), label.optString("en_next_step"));
        }

        JSONObject card = managementCards.optJSONObject(className);
        if (card != null) {
            JSONObject review = card.optJSONObject("review_status");
            appendLocalized(
                    guidance,
                    review == null ? "" : review.optString("mr"),
                    review == null ? "" : review.optString("en"));
            appendLocalized(
                    guidance,
                    localizedField(card, "recheck_clue", "mr"),
                    localizedField(card, "recheck_clue", "en"));
            appendLocalized(
                    guidance,
                    localizedField(card, "next_action", "mr"),
                    localizedField(card, "next_action", "en"));
            JSONArray cultural = card.optJSONArray("cultural_options");
            if (cultural != null && cultural.length() > 0) {
                guidance.append("\n\n").append(text(
                        "शेती व्यवस्थापनाचे पर्याय:",
                        "Cultural management options:"));
                for (int index = 0; index < cultural.length(); index++) {
                    JSONObject option = cultural.optJSONObject(index);
                    if (option != null) {
                        appendLocalized(guidance, option.optString("mr"), option.optString("en"));
                    }
                }
            }
            guidance.append("\n\n")
                    .append(text("स्रोत: ", "Source: "))
                    .append(card.optString("source_name"))
                    .append("\n")
                    .append(card.optString("source_url"));
        }
        guidance.append("\n\n").append(text(
                "कोणतीही फवारणी फक्त या निकालावरून ठरवू नका.",
                "Do not choose or apply a pesticide from this result alone."));
        return guidance.toString().trim();
    }

    private String localizedField(JSONObject object, String field, String language) {
        JSONObject value = object.optJSONObject(field);
        return value == null ? "" : value.optString(language);
    }

    private void appendLocalized(StringBuilder target, String marathi, String englishText) {
        String selected = english ? englishText : marathi;
        if (selected == null || selected.isEmpty()) {
            return;
        }
        target.append("\n\n").append(selected);
    }

    private void loadSavedModel() {
        if (!modelFile.isFile()) {
            return;
        }
        setStatus("फोनमधील जतन केलेले मॉडेल तपासत आहे… / Validating the saved model…");
        worker.execute(() -> {
            try {
                OrtSession loaded = openValidatedSession(modelFile);
                session = loaded;
                runOnUiThread(() -> setStatus(
                        "मॉडेल तयार आहे. / Model ready for local screening."));
            } catch (Exception exception) {
                runOnUiThread(() -> setStatus(
                        "जतन केलेले मॉडेल वापरता आले नाही: " + exception.getMessage()
                                + " / Import a compatible authorized model."));
            }
        });
    }

    private void importModel(Uri uri) {
        modelImporting = true;
        setStatus("मॉडेल फोनच्या खाजगी संचयात सुरक्षितपणे तपासत आहे… / Validating model in private storage…");
        worker.execute(() -> {
            File staging = new File(getFilesDir(), "model-import.pending");
            File backup = new File(getFilesDir(), "model-previous.backup");
            boolean previousMoved = false;
            boolean candidateInstalled = false;
            OrtSession loaded = null;
            try {
                String name = displayName(uri);
                if (!name.toLowerCase(Locale.ROOT).endsWith(".onnx")) {
                    throw new IOException("Choose a file with the .onnx extension.");
                }
                copyModel(uri, staging);
                try (OrtSession validation = openValidatedSession(staging)) {
                    // Opening the session validates the tensor signature and class order.
                }

                Files.deleteIfExists(backup.toPath());
                if (modelFile.exists()) {
                    Files.move(modelFile.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    previousMoved = true;
                }
                Files.move(staging.toPath(), modelFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                candidateInstalled = true;
                loaded = openValidatedSession(modelFile);
                if (previousMoved) {
                    Files.deleteIfExists(backup.toPath());
                }

                OrtSession previous = session;
                session = loaded;
                loaded = null;
                if (previous != null) {
                    try {
                        previous.close();
                    } catch (OrtException closeException) {
                        android.util.Log.e(
                                "CropScreen", "Could not close the previous ONNX session", closeException);
                        runOnUiThread(() -> {
                            modelImporting = false;
                            setStatus("मॉडेल आयात झाले; जुन्या सत्राची स्वच्छता पूर्ण झाली नाही. / Model imported, but old session cleanup reported an error.");
                        });
                        return;
                    }
                }
                runOnUiThread(() -> {
                    modelImporting = false;
                    setStatus("मॉडेल खाजगी संचयात जतन झाले; इंटरनेटशिवाय वापरता येईल. / Model saved privately for offline use.");
                });
            } catch (Exception exception) {
                if (loaded != null) {
                    try {
                        loaded.close();
                    } catch (OrtException closeException) {
                        exception.addSuppressed(closeException);
                    }
                }
                try {
                    if (candidateInstalled) {
                        Files.deleteIfExists(modelFile.toPath());
                    }
                    if (previousMoved && backup.exists()) {
                        Files.move(backup.toPath(), modelFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException restoreException) {
                    exception.addSuppressed(restoreException);
                }
                runOnUiThread(() -> {
                    modelImporting = false;
                    setStatus("मॉडेल आयात अयशस्वी: " + exception.getMessage()
                            + " / The previous saved model was retained when possible.");
                });
            } finally {
                try {
                    Files.deleteIfExists(staging.toPath());
                } catch (IOException cleanupException) {
                    android.util.Log.e("CropScreen", "Could not remove temporary model import", cleanupException);
                }
            }
        });
    }

    private void copyModel(Uri uri, File destination) throws IOException {
        long total = 0;
        try (InputStream input = getContentResolver().openInputStream(uri);
                FileOutputStream output = new FileOutputStream(destination, false)) {
            if (input == null) {
                throw new IOException("The model file could not be opened.");
            }
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_MODEL_BYTES) {
                    throw new IOException("The model exceeds the 512 MiB import limit.");
                }
                output.write(buffer, 0, count);
            }
        } catch (IOException exception) {
            Files.deleteIfExists(destination.toPath());
            throw exception;
        }
        if (total == 0) {
            Files.deleteIfExists(destination.toPath());
            throw new IOException("The selected model file is empty.");
        }
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) {
                    return cursor.getString(column);
                }
            }
        }
        return uri.getLastPathSegment() == null ? "" : uri.getLastPathSegment();
    }

    private OrtSession openValidatedSession(File file) throws OrtException {
        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        try {
            options.setIntraOpNumThreads(4);
            OrtSession loaded = environment.createSession(file.getAbsolutePath(), options);
            try {
                YoloDetector.validateSession(loaded);
                return loaded;
            } catch (Exception exception) {
                loaded.close();
                if (exception instanceof OrtException) {
                    throw (OrtException) exception;
                }
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        } finally {
            options.close();
        }
    }

    private void showFatalContentError(Exception exception) {
        TextView error = new TextView(this);
        error.setText(getString(R.string.offline_content_error, exception.getMessage()));
        error.setTextIsSelectable(true);
        error.setPadding(dp(20), dp(20), dp(20), dp(20));
        setContentView(error);
    }

    private void setStatus(String message) {
        if (statusView != null) {
            statusView.setText(message);
        }
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
