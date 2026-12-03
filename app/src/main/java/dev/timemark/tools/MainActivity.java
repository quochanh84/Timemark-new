package dev.timemark.tools;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("deprecation")
public final class MainActivity extends Activity {
    private static final int PICK_IMAGE = 1;
    private static final String TIMEMARK_PACKAGE = "com.oceangalaxy.camera.new";
    private static final int ACCENT = 0xff75e1cf;
    private static final int SURFACE = 0xff1c2a34;
    private static final int TEXT = 0xffe9f3f7;
    private static final int MUTED = 0xffaac0cb;
    private static final String TAG = "PhotoPrep";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private ImageView preview;
    private TextView emptyMessage;
    private TextView status;
    private Button choose;
    private Button rotate;
    private Button save;
    private Uri selected;
    private int quarterTurns;
    private Photos.Decoded decoded;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        createLayout();
        if (state != null) {
            String uri = state.getString("selected");
            if (uri != null) {
                load(Uri.parse(uri), state.getInt("quarterTurns"));
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (selected != null) {
            state.putString("selected", selected.toString());
            state.putInt("quarterTurns", quarterTurns);
        }
    }

    @Override
    protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    private void createLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff101820);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets safe = Build.VERSION.SDK_INT >= 30
                    ? insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout())
                    : insets.getSystemWindowInsets();
            view.setPadding(safe.left + dp(16), safe.top + dp(10),
                    safe.right + dp(16), safe.bottom + dp(8));
            return insets;
        });
        setContentView(root);

        TextView title = label("Chuẩn bị ảnh", 23, TEXT);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(rounded(SURFACE));
        LinearLayout.LayoutParams frameSize = new LinearLayout.LayoutParams(-1, 0, 1);
        frameSize.setMargins(0, dp(8), 0, dp(6));
        root.addView(frame, frameSize);

        preview = new ImageView(this);
        preview.setContentDescription("Ảnh xem trước");
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setPadding(dp(3), dp(3), dp(3), dp(3));
        frame.addView(preview, new FrameLayout.LayoutParams(-1, -1));

        emptyMessage = label("Chọn một ảnh từ thư viện", 16, MUTED);
        emptyMessage.setGravity(Gravity.CENTER);
        frame.addView(emptyMessage, new FrameLayout.LayoutParams(-1, -1));

        status = label("", 14, MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout actions = new LinearLayout(this);
        root.addView(actions, new LinearLayout.LayoutParams(-1, -2));
        choose = button("Chọn ảnh", false, this::chooseImage);
        rotate = button("Xoay 90°", false, this::rotateImage);
        save = button("Lưu bản sao", true, this::saveImage);
        addAction(actions, choose, false);
        addAction(actions, rotate, true);
        addAction(actions, save, true);

        Button open = button("Mở TimeMark", false, this::openTimeMark);
        LinearLayout.LayoutParams openSize = new LinearLayout.LayoutParams(-1, -2);
        openSize.topMargin = dp(6);
        root.addView(open, openSize);
        setBusy(false);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(12));
        return background;
    }

    private TextView label(String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button button(String text, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setTextSize(14);
        button.setTextColor(primary ? Color.BLACK : TEXT);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                primary ? ACCENT : SURFACE));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(4), 0, dp(4), 0);
        button.setMinimumHeight(dp(48));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private void addAction(LinearLayout actions, Button button, boolean margin) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -2, 1);
        if (margin) {
            size.setMarginStart(dp(6));
        }
        actions.addView(button, size);
    }

    private void chooseImage() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try {
            startActivityForResult(picker, PICK_IMAGE);
        } catch (ActivityNotFoundException error) {
            status.setText("Thiết bị không có trình chọn ảnh.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_IMAGE && result == RESULT_OK && data != null && data.getData() != null) {
            load(data.getData(), null);
        }
    }

    private void load(Uri input, Integer restoredTurns) {
        setBusy(true);
        status.setText("Đang đọc ảnh…");
        worker.execute(() -> {
            try {
                Photos.Decoded image = Photos.decode(getContentResolver(), input, Photos.PREVIEW_EDGE);
                int turns = restoredTurns == null ? image.automaticTurns() : restoredTurns;
                BitmapResult result = new BitmapResult(image, Photos.rotate(image.bitmap(), turns));
                runOnUiThread(() -> {
                    if (isDestroyed()) {
                        return;
                    }
                    selected = input;
                    decoded = result.source();
                    quarterTurns = turns;
                    showPhoto(result.preview());
                    status.setText(restoredTurns == null && turns == 1 ? "Đã xoay ảnh 4:3 sang dọc." : "");
                    setBusy(false);
                });
            } catch (IOException | RuntimeException error) {
                reportFailure("Không đọc được ảnh. Hãy chọn ảnh khác.", error);
            }
        });
    }

    private record BitmapResult(Photos.Decoded source, android.graphics.Bitmap preview) {}

    private void rotateImage() {
        setBusy(true);
        android.graphics.Bitmap source = decoded.bitmap();
        int turns = (quarterTurns + 1) % 4;
        worker.execute(() -> {
            try {
                android.graphics.Bitmap rotated = Photos.rotate(source, turns);
                runOnUiThread(() -> {
                    if (isDestroyed()) {
                        return;
                    }
                    quarterTurns = turns;
                    showPhoto(rotated);
                    status.setText("");
                    setBusy(false);
                });
            } catch (RuntimeException error) {
                reportFailure("Không xoay được ảnh.", error);
            }
        });
    }

    private void showPhoto(android.graphics.Bitmap image) {
        preview.setImageBitmap(image);
        emptyMessage.setVisibility(View.GONE);
    }

    private void saveImage() {
        setBusy(true);
        status.setText("Đang lưu bản sao…");
        Uri input = selected;
        int turns = quarterTurns;
        worker.execute(() -> {
            try {
                Photos.saveCopy(getContentResolver(), input, turns);
                runOnUiThread(() -> {
                    if (!isDestroyed()) {
                        status.setText("Đã lưu bản sao trong album AnhDaChuanBi.");
                        setBusy(false);
                    }
                });
            } catch (IOException | RuntimeException error) {
                reportFailure("Không lưu được bản sao. Hãy thử lại.", error);
            }
        });
    }

    private void openTimeMark() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(TIMEMARK_PACKAGE);
        if (launch != null) {
            try {
                startActivity(launch);
                return;
            } catch (ActivityNotFoundException ignored) {
                // The package may have been removed after lookup.
            }
        }
        status.setText("Chưa tìm thấy TimeMark trên thiết bị.");
    }

    private void reportFailure(String message, Exception error) {
        Log.w(TAG, error.getClass().getSimpleName());
        runOnUiThread(() -> {
            if (!isDestroyed()) {
                status.setText(message);
                setBusy(false);
            }
        });
    }

    private void setBusy(boolean busy) {
        setEnabled(choose, !busy);
        setEnabled(rotate, !busy && selected != null);
        setEnabled(save, !busy && selected != null);
    }

    private void setEnabled(Button button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.42f);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
