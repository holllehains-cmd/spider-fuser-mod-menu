package com.suitmod;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.WeakHashMap;

public class SuitModMenu implements Application.ActivityLifecycleCallbacks {
    static final String TAG = "StretchMod";

    private Activity mActivity;
    private LinearLayout mPanel;
    private Button mToggleBtn;
    private boolean mVisible = false;
    private float currentScale = 1.0f; // Коэффициент растяга (1.0 = 100%)

    public static class Installer implements Application.ActivityLifecycleCallbacks {
        private final WeakHashMap<Activity, SuitModMenu> mInstalled = new WeakHashMap<>();

        @Override
        public void onActivityCreated(Activity a, Bundle b) {
            if (mInstalled.containsKey(a)) return;
            SuitModMenu menu = new SuitModMenu();
            menu.attach(a);
            mInstalled.put(a, menu);
        }
        @Override public void onActivityStarted(Activity a) {}
        @Override public void onActivityResumed(Activity a) {}
        @Override public void onActivityPaused(Activity a) {}
        @Override public void onActivityStopped(Activity a) {}
        @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        @Override public void onActivityDestroyed(Activity a) { mInstalled.remove(a); }
    }

    void attach(Activity a) {
        mActivity = a;
        a.getWindow().getDecorView().getViewTreeObserver()
            .addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                boolean done = false;
                @Override public void onGlobalLayout() {
                    if (done) return;
                    ViewGroup root = findRoot(a);
                    if (root == null) return;
                    done = true;
                    buildOverlay(a, root);
                }
            });
    }

    ViewGroup findRoot(Activity a) {
        ViewGroup dec = (ViewGroup) a.getWindow().getDecorView();
        ViewGroup result = findGameView(dec);
        return result != null ? result : dec;
    }

    ViewGroup findGameView(ViewGroup vg) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View v = vg.getChildAt(i);
            String name = v.getClass().getSimpleName();
            if (name.contains("Godot") || name.contains("GL") || name.contains("Surface")) {
                return vg; 
            }
            if (v instanceof ViewGroup) {
                ViewGroup r = findGameView((ViewGroup) v);
                if (r != null) return r;
            }
        }
        return null;
    }

    View.OnTouchListener createDragListener(View targetView, boolean isToggleButton) {
        return new View.OnTouchListener() {
            private float initialX, initialY;
            private int initialLeftMargin, initialTopMargin;
            private boolean isDragging = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) targetView.getLayoutParams();
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = event.getRawX();
                        initialY = event.getRawY();
                        initialLeftMargin = params.leftMargin;
                        initialTopMargin = params.topMargin;
                        isDragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float deltaX = event.getRawX() - initialX;
                        float deltaY = event.getRawY() - initialY;
                        if (!isDragging && (Math.abs(deltaX) > 15 || Math.abs(deltaY) > 15)) {
                            isDragging = true;
                        }
                        if (isDragging) {
                            params.leftMargin = initialLeftMargin + (int) deltaX;
                            params.topMargin = initialTopMargin + (int) deltaY;
                            targetView.setLayoutParams(params);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!isDragging && isToggleButton) {
                            mVisible = !mVisible;
                            mPanel.setVisibility(mVisible ? View.VISIBLE : View.GONE);
                        }
                        return true;
                }
                return false;
            }
        };
    }

    void buildOverlay(Activity a, ViewGroup root) {
        DisplayMetrics dm = new DisplayMetrics();
        a.getWindowManager().getDefaultDisplay().getMetrics(dm);
        float dp = dm.density;
        int screenWidth = dm.widthPixels;

        // Кнопка открытия
        mToggleBtn = new Button(a);
        mToggleBtn.setText("↔");
        mToggleBtn.setTextSize(20);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(0xCC1A1A2E);
        btnBg.setCornerRadius(8 * dp);
        mToggleBtn.setBackground(btnBg);
        mToggleBtn.setTextColor(0xFFFFFFFF);

        FrameLayout.LayoutParams toggleLP = new FrameLayout.LayoutParams((int)(50*dp), (int)(50*dp));
        toggleLP.gravity = Gravity.TOP | Gravity.START;
        toggleLP.topMargin = (int)(80*dp);
        toggleLP.leftMargin = screenWidth - (int)(50*dp) - (int)(16*dp);
        mToggleBtn.setLayoutParams(toggleLP);
        mToggleBtn.setOnTouchListener(createDragListener(mToggleBtn, true));

        // Панель меню (все размеры в dp, чтобы масштабировалось под экран)
        mPanel = new LinearLayout(a);
        mPanel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(0xEE0D0D1A);
        panelBg.setCornerRadius(12*dp);
        mPanel.setBackground(panelBg);
        mPanel.setPadding((int)(16*dp),(int)(16*dp),(int)(16*dp),(int)(16*dp));

        FrameLayout.LayoutParams panelLP = new FrameLayout.LayoutParams((int)(240*dp), ViewGroup.LayoutParams.WRAP_CONTENT);
        panelLP.gravity = Gravity.TOP | Gravity.START;
        panelLP.topMargin = (int)(140*dp);
        panelLP.leftMargin = screenWidth - (int)(240*dp) - (int)(16*dp);
        mPanel.setLayoutParams(panelLP);

        TextView title = new TextView(a);
        title.setText("Растяг экрана (X)");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(16);
        title.setPadding(0, 0, 0, (int)(8*dp));
        title.setOnTouchListener(createDragListener(mPanel, false));
        mPanel.addView(title);

        final TextView valueText = new TextView(a);
        valueText.setText("100%");
        valueText.setTextColor(0xFFE94560);
        valueText.setTextSize(14);
        mPanel.addView(valueText);

        SeekBar seekBar = new SeekBar(a);
        seekBar.setMax(100); // 0 -> 100% (1.0x), 100 -> 200% (2.0x)
        seekBar.setProgress(0);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                currentScale = 1.0f + (progress / 100.0f);
                valueText.setText("Ширина: " + Math.round(currentScale * 100) + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        mPanel.addView(seekBar);

        Button applyBtn = new Button(a);
        applyBtn.setText("ПРИМЕНИТЬ");
        applyBtn.setTextSize(12);
        applyBtn.setAllCaps(false);
        GradientDrawable applyBg = new GradientDrawable();
        applyBg.setColor(0xFF16213E);
        applyBg.setCornerRadius(8 * dp);
        applyBtn.setBackground(applyBg);
        applyBtn.setTextColor(0xFFFFFFFF);
        applyBtn.setOnClickListener(v -> applyStretch(a));
        mPanel.addView(applyBtn);

        mPanel.setVisibility(View.GONE);

        FrameLayout overlay = new FrameLayout(a);
        FrameLayout.LayoutParams overlayLP = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        overlay.setLayoutParams(overlayLP);
        overlay.addView(mToggleBtn);
        overlay.addView(mPanel);

        root.addView(overlay);
    }

    // Метод настоящего растягивания без зума
    void applyStretch(Activity a) {
        ViewGroup root = (ViewGroup) a.getWindow().getDecorView();
        View gameView = findGameView(root);
        
        if (gameView != null) {
            ViewGroup parent = (ViewGroup) gameView.getParent();
            if (parent == null) return;

            int parentWidth = parent.getWidth();
            int parentHeight = parent.getHeight();

            ViewGroup.LayoutParams lp = gameView.getLayoutParams();
            
            // Меняем физическую ширину окна
            lp.width = (int) (parentWidth * currentScale);
            lp.height = parentHeight;
            
            // Центрируем, чтобы растягивалось из центра, а не из угла
            if (lp instanceof FrameLayout.LayoutParams) {
                ((FrameLayout.LayoutParams) lp).gravity = Gravity.CENTER;
            }
            
            gameView.setLayoutParams(lp);
            gameView.requestLayout();
            Log.d(TAG, "Width stretched to: " + lp.width);
        }
    }

    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityPaused(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    @Override public void onActivityDestroyed(Activity a) {}
}
