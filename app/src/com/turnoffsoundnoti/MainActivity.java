package com.turnoffsoundnoti;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    // Tokyo Midnight palette (60-30-10 + dark utility contrast)
    private static final int COLOR_BG = 0xFF0A1114;
    private static final int COLOR_SURFACE = 0xFF121C21;
    private static final int COLOR_SURFACE_ON = 0xFF17252B;
    private static final int COLOR_SURFACE_STROKE = 0x1AFFFFFF;
    private static final int COLOR_SURFACE_ON_STROKE = 0x4DE59654;

    private static final int COLOR_GLASS_IDLE_TOP = 0xFF1B272E;
    private static final int COLOR_GLASS_IDLE_BOTTOM = 0xFF121B20;
    private static final int COLOR_GLASS_IDLE_STROKE = 0x26FFFFFF;

    private static final int COLOR_GLASS_ACTIVE_TOP = 0xFF1E4E4C;
    private static final int COLOR_GLASS_ACTIVE_BOTTOM = 0xFF122C2E;
    private static final int COLOR_GLASS_ACTIVE_STROKE = 0x593CC4BC;

    private static final int COLOR_GLASS_SPECULAR_TOP = 0x22FFFFFF;
    private static final int COLOR_GLASS_SPECULAR_MID = 0x06FFFFFF;
    private static final int COLOR_GLASS_SPECULAR_CLEAR = 0x00FFFFFF;

    private static final int COLOR_SEARCH_TOP = 0xFF152026;
    private static final int COLOR_SEARCH_BOTTOM = 0xFF10191E;
    private static final int COLOR_SEARCH_STROKE = 0x24FFFFFF;

    private static final int COLOR_PERM_TOP = 0xFF2A2117;
    private static final int COLOR_PERM_BOTTOM = 0xFF1C1712;
    private static final int COLOR_PERM_STROKE = 0x66E59654;

    private static final int COLOR_TEAL = 0xFF3CC4BC;
    private static final int COLOR_TEAL_BADGE_BG = 0x263CC4BC;
    private static final int COLOR_TEAL_BADGE_STROKE = 0x593CC4BC;

    private static final int COLOR_AMBER = 0xFFE59654;
    private static final int COLOR_AMBER_DARK = 0xFFC97D40;

    private static final int COLOR_DANGER_TEXT = 0xFFF28B82;
    private static final int COLOR_DANGER_TOP = 0x29E53935;
    private static final int COLOR_DANGER_BOTTOM = 0x1AE53935;
    private static final int COLOR_DANGER_STROKE = 0x55F28B82;

    private static final int COLOR_SWITCH_OFF_TRACK = 0xFF24333B;
    private static final int COLOR_SWITCH_OFF_STROKE = 0x28FFFFFF;

    private static final int COLOR_TEXT_PRIMARY = 0xFFF4E6D2;
    private static final int COLOR_TEXT_SECONDARY = 0xFF8FA3AD;
    private static final int COLOR_TEXT_HINT = 0xFF60747E;
    private static final int COLOR_RIPPLE = 0x26FFFFFF;

    private static class AppItem {
        String packageName;
        String label;
        Drawable icon;
        int notiCount;
        boolean hasActiveNoti;
        boolean soundAllowed;
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final PathInterpolator easeStandard = new PathInterpolator(0.4f, 0f, 0.2f, 1f);

    private LinearLayout masterCard;
    private TextView masterStatusBadge;
    private Switch masterSwitch;
    private TextView statusText;
    private TextView countSummaryText;
    private LinearLayout permBanner;
    private EditText searchInput;
    private Button filterBtn;
    private ListView listView;
    private AppListAdapter adapter;

    private final List<AppItem> allApps = new ArrayList<AppItem>();
    private final List<AppItem> filteredApps = new ArrayList<AppItem>();
    private boolean onlyNotiOrAllowed = false;
    private boolean updatingMasterSwitch = false;
    private Boolean lastMasterActive = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        scanApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatusUi();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable roundedBg(int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0 && strokeColor != 0) {
            gd.setStroke(dp(strokeDp), strokeColor);
        }
        return gd;
    }

    private Drawable liquidGlassBg(int topColor, int bottomColor, int strokeColor, int radiusDp) {
        GradientDrawable base = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topColor, bottomColor});
        base.setCornerRadius(dp(radiusDp));
        base.setStroke(dp(1), strokeColor);

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{COLOR_GLASS_SPECULAR_TOP, COLOR_GLASS_SPECULAR_MID, COLOR_GLASS_SPECULAR_CLEAR});
        sheen.setCornerRadius(dp(Math.max(0, radiusDp - 1)));

        LayerDrawable layer = new LayerDrawable(new Drawable[]{base, sheen});
        int inset = dp(1);
        layer.setLayerInset(1, inset, inset, inset, inset);
        return layer;
    }

    private Drawable rippleBg(Drawable content, int radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(COLOR_RIPPLE), content, mask);
    }

    private void styleSwitch(Switch sw, int activeTrackColor) {
        sw.setShowText(false);
        sw.setSwitchMinWidth(dp(46));
        sw.setPadding(0, 0, 0, 0);

        GradientDrawable trackOn = new GradientDrawable();
        trackOn.setShape(GradientDrawable.RECTANGLE);
        trackOn.setCornerRadius(dp(13));
        trackOn.setSize(dp(46), dp(26));
        trackOn.setColor(activeTrackColor);

        GradientDrawable trackOff = new GradientDrawable();
        trackOff.setShape(GradientDrawable.RECTANGLE);
        trackOff.setCornerRadius(dp(13));
        trackOff.setSize(dp(46), dp(26));
        trackOff.setColor(COLOR_SWITCH_OFF_TRACK);
        trackOff.setStroke(dp(1), COLOR_SWITCH_OFF_STROKE);

        StateListDrawable track = new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked}, trackOn);
        track.addState(new int[]{}, trackOff);

        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setSize(dp(20), dp(20));
        thumb.setColor(COLOR_TEXT_PRIMARY);
        thumb.setStroke(dp(3), 0x00000000);

        sw.setTrackDrawable(track);
        sw.setThumbDrawable(thumb);
    }

    private Button makePillBtn(String text, int textColor, int fillTop, int fillBottom, int strokeColor, int radiusDp) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setTextColor(textColor);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setBackground(rippleBg(liquidGlassBg(fillTop, fillBottom, strokeColor, radiusDp), radiusDp));
        b.setPadding(dp(12), 0, dp(12), 0);
        return b;
    }

    private void updateFilterBtnStyle() {
        filterBtn.setText(onlyNotiOrAllowed ? "Lọc: Có TB / ON" : "Lọc: Tất cả");
        if (onlyNotiOrAllowed) {
            filterBtn.setTextColor(COLOR_TEAL);
            filterBtn.setBackground(rippleBg(
                    liquidGlassBg(COLOR_GLASS_ACTIVE_TOP, COLOR_GLASS_ACTIVE_BOTTOM, COLOR_GLASS_ACTIVE_STROKE, 18),
                    18));
        } else {
            filterBtn.setTextColor(COLOR_TEXT_PRIMARY);
            filterBtn.setBackground(rippleBg(
                    liquidGlassBg(COLOR_GLASS_IDLE_TOP, COLOR_GLASS_IDLE_BOTTOM, COLOR_GLASS_IDLE_STROKE, 18),
                    18));
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);

        // Clean Dark Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(16), dp(16), dp(16), dp(10));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText("Tắt Tiếng Thông Báo");
        title.setTextColor(COLOR_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Chuông gọi & báo thức luôn mở • Thông báo im tiếng");
        subtitle.setTextColor(COLOR_TEXT_SECONDARY);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subtitle.setPadding(0, dp(2), dp(8), 0);
        titleCol.addView(subtitle);

        Button muteAllBtn = makePillBtn(
                "Tắt hết",
                COLOR_DANGER_TEXT,
                COLOR_DANGER_TOP,
                COLOR_DANGER_BOTTOM,
                COLOR_DANGER_STROKE,
                16);
        LinearLayout.LayoutParams muteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
        muteAllBtn.setLayoutParams(muteLp);
        muteAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmMuteAll();
            }
        });

        topBar.addView(titleCol);
        topBar.addView(muteAllBtn);
        root.addView(topBar);

        // Permission banner (hidden when permissions granted)
        permBanner = new LinearLayout(this);
        permBanner.setOrientation(LinearLayout.VERTICAL);
        permBanner.setBackground(liquidGlassBg(COLOR_PERM_TOP, COLOR_PERM_BOTTOM, COLOR_PERM_STROKE, 16));
        permBanner.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams permLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        permLp.setMargins(dp(16), dp(2), dp(16), dp(8));
        permBanner.setLayoutParams(permLp);
        permBanner.setVisibility(View.GONE);
        root.addView(permBanner);

        // Hero Master Card (Liquid Glass Control Layer)
        masterCard = new LinearLayout(this);
        masterCard.setOrientation(LinearLayout.VERTICAL);
        masterCard.setBackground(liquidGlassBg(
                COLOR_GLASS_IDLE_TOP, COLOR_GLASS_IDLE_BOTTOM, COLOR_GLASS_IDLE_STROKE, 20));
        masterCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(dp(16), dp(4), dp(16), dp(10));
        masterCard.setLayoutParams(cardLp);

        LinearLayout badgeRow = new LinearLayout(this);
        badgeRow.setOrientation(LinearLayout.HORIZONTAL);
        badgeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams badgeRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeRowLp.bottomMargin = dp(10);
        badgeRow.setLayoutParams(badgeRowLp);

        masterStatusBadge = new TextView(this);
        masterStatusBadge.setText("○ ĐANG TẮT");
        masterStatusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        masterStatusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        masterStatusBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        masterStatusBadge.setTextColor(COLOR_TEXT_SECONDARY);
        masterStatusBadge.setBackground(roundedBg(0x14FFFFFF, 0x24FFFFFF, 1, 12));
        badgeRow.addView(masterStatusBadge);

        TextView heroTag = new TextView(this);
        heroTag.setText("Bộ lọc âm thanh");
        heroTag.setTextColor(COLOR_TEXT_SECONDARY);
        heroTag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        heroTag.setPadding(dp(10), 0, 0, 0);
        badgeRow.addView(heroTag);

        masterCard.addView(badgeRow);

        LinearLayout masterRow = new LinearLayout(this);
        masterRow.setOrientation(LinearLayout.HORIZONTAL);
        masterRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout masterTextCol = new LinearLayout(this);
        masterTextCol.setOrientation(LinearLayout.VERTICAL);
        masterTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView masterLabel = new TextView(this);
        masterLabel.setText("Chế độ Im lặng thông báo");
        masterLabel.setTextColor(COLOR_TEXT_PRIMARY);
        masterLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        masterLabel.setTypeface(Typeface.DEFAULT_BOLD);
        masterTextCol.addView(masterLabel);

        statusText = new TextView(this);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusText.setPadding(0, dp(3), dp(12), 0);
        masterTextCol.addView(statusText);

        masterSwitch = new Switch(this);
        styleSwitch(masterSwitch, COLOR_TEAL);
        masterSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (updatingMasterSwitch) return;
                if (isChecked) {
                    if (!DndController.hasPolicyAccess(MainActivity.this)) {
                        updatingMasterSwitch = true;
                        masterSwitch.setChecked(false);
                        updatingMasterSwitch = false;
                        Toast.makeText(MainActivity.this, "Cần cấp quyền Không làm phiền trước", Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                        return;
                    }
                    DndController.enableSilentNotifications(MainActivity.this);
                    Toast.makeText(MainActivity.this, "Đã BẬT: Chỉ chuông điện thoại & báo thức được kêu", Toast.LENGTH_SHORT).show();
                } else {
                    DndController.disableSilentNotifications(MainActivity.this);
                    NotiFilterService.stopAllSounds();
                    Toast.makeText(MainActivity.this, "Đã TẮT: Thông báo kêu lại bình thường", Toast.LENGTH_SHORT).show();
                }
                refreshStatusUi();
            }
        });

        masterRow.addView(masterTextCol);
        masterRow.addView(masterSwitch);
        masterCard.addView(masterRow);

        root.addView(masterCard);

        // Search & Quick Controls
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(dp(16), 0, dp(16), dp(8));

        searchInput = new EditText(this);
        searchInput.setHint("Tìm nhanh ứng dụng (Zalo, Shopee, Facebook...)");
        searchInput.setSingleLine(true);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        searchInput.setTextColor(COLOR_TEXT_PRIMARY);
        searchInput.setHintTextColor(COLOR_TEXT_HINT);
        searchInput.setBackground(liquidGlassBg(
                COLOR_SEARCH_TOP, COLOR_SEARCH_BOTTOM, COLOR_SEARCH_STROKE, 14));
        searchInput.setPadding(dp(14), dp(11), dp(14), dp(11));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        controls.addView(searchInput);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnRowLp.topMargin = dp(8);
        btnRow.setLayoutParams(btnRowLp);

        filterBtn = makePillBtn(
                "Lọc: Tất cả",
                COLOR_TEXT_PRIMARY,
                COLOR_GLASS_IDLE_TOP,
                COLOR_GLASS_IDLE_BOTTOM,
                COLOR_GLASS_IDLE_STROKE,
                18);
        filterBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onlyNotiOrAllowed = !onlyNotiOrAllowed;
                updateFilterBtnStyle();
                applyFilter();
            }
        });

        Button rescanBtn = makePillBtn(
                "Quét lại",
                COLOR_TEXT_PRIMARY,
                COLOR_GLASS_IDLE_TOP,
                COLOR_GLASS_IDLE_BOTTOM,
                COLOR_GLASS_IDLE_STROKE,
                18);
        rescanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                scanApps();
            }
        });

        LinearLayout.LayoutParams filterLp = new LinearLayout.LayoutParams(0, dp(36), 1.2f);
        filterLp.rightMargin = dp(8);
        filterBtn.setLayoutParams(filterLp);

        LinearLayout.LayoutParams rescanLp = new LinearLayout.LayoutParams(0, dp(36), 0.8f);
        rescanBtn.setLayoutParams(rescanLp);

        btnRow.addView(filterBtn);
        btnRow.addView(rescanBtn);
        controls.addView(btnRow);

        countSummaryText = new TextView(this);
        countSummaryText.setText("Đang quét danh sách ứng dụng...");
        countSummaryText.setTextColor(COLOR_TEXT_SECONDARY);
        countSummaryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        countSummaryText.setPadding(dp(2), dp(8), 0, dp(2));
        controls.addView(countSummaryText);

        root.addView(controls);

        // App list (Opaque Content Layer)
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(dp(8));
        listView.setPadding(dp(16), 0, dp(16), dp(16));
        listView.setClipToPadding(false);
        listView.setCacheColorHint(COLOR_BG);
        listView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        adapter = new AppListAdapter();
        listView.setAdapter(adapter);
        root.addView(listView);

        setContentView(root);
    }

    private void confirmMuteAll() {
        int allowedCount = 0;
        for (AppItem item : allApps) {
            if (item.soundAllowed) allowedCount++;
        }
        if (allowedCount == 0) {
            Toast.makeText(this, "Tất cả app đều đang im lặng rồi", Toast.LENGTH_SHORT).show();
            return;
        }
        final int count = allowedCount;
        new AlertDialog.Builder(this)
                .setTitle("Tắt tiếng tất cả ứng dụng?")
                .setMessage("Gạt OFF toàn bộ " + count + " ứng dụng đang cho phép kêu. Chuông điện thoại và báo thức vẫn hoạt động bình thường.")
                .setPositiveButton("Tắt hết", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Prefs.clearAllAllowed(MainActivity.this);
                        for (AppItem item : allApps) {
                            item.soundAllowed = false;
                        }
                        applyFilter();
                        Toast.makeText(MainActivity.this, "Đã gạt OFF tất cả app (chỉ chuông điện thoại kêu)", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void refreshStatusUi() {
        boolean hasPolicy = DndController.hasPolicyAccess(this);
        boolean hasListener = DndController.hasListenerAccess(this);

        permBanner.removeAllViews();
        if (!hasPolicy || !hasListener) {
            permBanner.setVisibility(View.VISIBLE);
            TextView warn = new TextView(this);
            warn.setText("Cần cấp quyền để app hoạt động:");
            warn.setTextColor(COLOR_AMBER);
            warn.setTypeface(Typeface.DEFAULT_BOLD);
            warn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            permBanner.addView(warn);

            if (!hasPolicy) {
                Button b = makePillBtn(
                        "1. Cấp quyền Không làm phiền (DND)",
                        COLOR_BG,
                        COLOR_AMBER,
                        COLOR_AMBER_DARK,
                        COLOR_AMBER,
                        12);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
                lp.topMargin = dp(8);
                b.setLayoutParams(lp);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    }
                });
                permBanner.addView(b);
            }
            if (!hasListener) {
                Button b = makePillBtn(
                        "2. Cấp quyền Đọc thông báo",
                        COLOR_BG,
                        COLOR_AMBER,
                        COLOR_AMBER_DARK,
                        COLOR_AMBER,
                        12);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
                lp.topMargin = dp(8);
                b.setLayoutParams(lp);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                    }
                });
                permBanner.addView(b);
            }
        } else {
            permBanner.setVisibility(View.GONE);
        }

        boolean active = Prefs.isMasterEnabled(this) && DndController.isDndActive(this);
        updatingMasterSwitch = true;
        masterSwitch.setChecked(active);
        updatingMasterSwitch = false;

        boolean stateChanged = lastMasterActive != null && lastMasterActive.booleanValue() != active;
        lastMasterActive = Boolean.valueOf(active);

        if (active) {
            masterCard.setBackground(liquidGlassBg(
                    COLOR_GLASS_ACTIVE_TOP, COLOR_GLASS_ACTIVE_BOTTOM, COLOR_GLASS_ACTIVE_STROKE, 20));
            masterStatusBadge.setText("● ĐANG BẬT");
            masterStatusBadge.setTextColor(COLOR_TEAL);
            masterStatusBadge.setBackground(roundedBg(COLOR_TEAL_BADGE_BG, COLOR_TEAL_BADGE_STROKE, 1, 12));
            statusText.setText("Chỉ chuông điện thoại, báo thức & app gạt ON mới kêu");
            statusText.setTextColor(COLOR_TEXT_PRIMARY);
        } else {
            masterCard.setBackground(liquidGlassBg(
                    COLOR_GLASS_IDLE_TOP, COLOR_GLASS_IDLE_BOTTOM, COLOR_GLASS_IDLE_STROKE, 20));
            masterStatusBadge.setText("○ ĐANG TẮT");
            masterStatusBadge.setTextColor(COLOR_TEXT_SECONDARY);
            masterStatusBadge.setBackground(roundedBg(0x14FFFFFF, 0x24FFFFFF, 1, 12));
            statusText.setText("Mọi thông báo đang kêu như bình thường");
            statusText.setTextColor(COLOR_TEXT_SECONDARY);
        }

        if (stateChanged) {
            masterCard.animate().cancel();
            masterCard.setAlpha(0.88f);
            masterCard.setScaleX(0.985f);
            masterCard.setScaleY(0.985f);
            masterCard.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(200)
                    .setInterpolator(easeStandard)
                    .start();
        }
    }

    private void scanApps() {
        countSummaryText.setText("Đang quét ứng dụng...");
        executor.execute(new Runnable() {
            @Override
            public void run() {
                PackageManager pm = getPackageManager();
                Set<String> allowed = Prefs.getAllowedPackages(MainActivity.this);
                Set<String> activeNotiPkgs = NotiFilterService.getActiveNotificationPackages();

                // Lấy tất cả app có icon trên màn hình chính (nhanh & gọn)
                Intent launchIntent = new Intent(Intent.ACTION_MAIN, null);
                launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> launchables = pm.queryIntentActivities(launchIntent, 0);

                Map<String, ApplicationInfo> map = new HashMap<String, ApplicationInfo>();
                for (ResolveInfo ri : launchables) {
                    if (ri.activityInfo != null && ri.activityInfo.applicationInfo != null) {
                        String pkg = ri.activityInfo.packageName;
                        if (!pkg.equals(getPackageName())) {
                            map.put(pkg, ri.activityInfo.applicationInfo);
                        }
                    }
                }
                // Bổ sung thêm các app đang có thông báo trên thanh trạng thái
                for (String pkg : activeNotiPkgs) {
                    if (!map.containsKey(pkg) && !pkg.equals(getPackageName())) {
                        try {
                            map.put(pkg, pm.getApplicationInfo(pkg, 0));
                        } catch (PackageManager.NameNotFoundException ignored) {}
                    }
                }

                final List<AppItem> result = new ArrayList<AppItem>(map.size());
                for (Map.Entry<String, ApplicationInfo> entry : map.entrySet()) {
                    ApplicationInfo ai = entry.getValue();
                    AppItem item = new AppItem();
                    item.packageName = entry.getKey();
                    CharSequence lbl = pm.getApplicationLabel(ai);
                    item.label = lbl != null ? lbl.toString() : item.packageName;
                    try {
                        item.icon = pm.getApplicationIcon(ai);
                    } catch (Throwable ignored) {}
                    item.notiCount = Prefs.getNotiCount(MainActivity.this, item.packageName);
                    item.hasActiveNoti = activeNotiPkgs.contains(item.packageName);
                    item.soundAllowed = allowed.contains(item.packageName);
                    result.add(item);
                }

                Collections.sort(result, new Comparator<AppItem>() {
                    @Override
                    public int compare(AppItem a, AppItem b) {
                        if (a.soundAllowed != b.soundAllowed) return a.soundAllowed ? -1 : 1;
                        if (a.hasActiveNoti != b.hasActiveNoti) return a.hasActiveNoti ? -1 : 1;
                        if (a.notiCount != b.notiCount) return Integer.compare(b.notiCount, a.notiCount);
                        return a.label.compareToIgnoreCase(b.label);
                    }
                });

                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        allApps.clear();
                        allApps.addAll(result);
                        applyFilter();
                    }
                });
            }
        });
    }

    private void applyFilter() {
        String q = searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        filteredApps.clear();
        int allowedCount = 0;
        for (AppItem item : allApps) {
            if (item.soundAllowed) allowedCount++;
            if (onlyNotiOrAllowed && !item.soundAllowed && !item.hasActiveNoti && item.notiCount == 0) {
                continue;
            }
            if (!q.isEmpty()) {
                if (!item.label.toLowerCase(Locale.ROOT).contains(q)
                        && !item.packageName.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
            }
            filteredApps.add(item);
        }
        countSummaryText.setText("Tìm thấy " + allApps.size() + " app • Đang cho phép kêu: " + allowedCount
                + " • Gạt ON = Cho kêu, OFF = Im lặng");
        adapter.notifyDataSetChanged();
    }

    private void openAppNotificationSettings(String pkg) {
        try {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
            startActivity(i);
        } catch (Throwable t) {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
            startActivity(i);
        }
    }

    private class AppListAdapter extends BaseAdapter {
        @Override public int getCount() { return filteredApps.size(); }
        @Override public Object getItem(int position) { return filteredApps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder vh;
            if (convertView == null) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(11), dp(12), dp(11));

                ImageView icon = new ImageView(MainActivity.this);
                LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(40), dp(40));
                iconLp.rightMargin = dp(12);
                icon.setLayoutParams(iconLp);

                LinearLayout textCol = new LinearLayout(MainActivity.this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView name = new TextView(MainActivity.this);
                name.setTextColor(COLOR_TEXT_PRIMARY);
                name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                name.setTypeface(Typeface.DEFAULT_BOLD);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);

                TextView sub = new TextView(MainActivity.this);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                sub.setPadding(0, dp(2), dp(8), 0);

                textCol.addView(name);
                textCol.addView(sub);

                Switch sw = new Switch(MainActivity.this);
                styleSwitch(sw, COLOR_AMBER);

                row.addView(icon);
                row.addView(textCol);
                row.addView(sw);

                vh = new ViewHolder();
                vh.icon = icon;
                vh.name = name;
                vh.sub = sub;
                vh.sw = sw;
                row.setTag(vh);
                convertView = row;
            } else {
                vh = (ViewHolder) convertView.getTag();
            }

            final AppItem item = filteredApps.get(position);
            convertView.setBackground(rippleBg(
                    roundedBg(
                            item.soundAllowed ? COLOR_SURFACE_ON : COLOR_SURFACE,
                            item.soundAllowed ? COLOR_SURFACE_ON_STROKE : COLOR_SURFACE_STROKE,
                            1,
                            14),
                    14));

            vh.icon.setImageDrawable(item.icon);
            vh.name.setText(item.label);

            StringBuilder sb = new StringBuilder();
            sb.append(item.soundAllowed ? "ON (Được phép kêu)" : "OFF (Im lặng)");
            if (item.hasActiveNoti) sb.append(" • Đang có TB");
            if (item.notiCount > 0) sb.append(" • ").append(item.notiCount).append(" TB");
            vh.sub.setText(sb.toString());
            vh.sub.setTextColor(item.soundAllowed ? COLOR_AMBER : COLOR_TEXT_SECONDARY);

            vh.sw.setOnCheckedChangeListener(null);
            vh.sw.setChecked(item.soundAllowed);
            vh.sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    item.soundAllowed = isChecked;
                    Prefs.setAppSoundAllowed(MainActivity.this, item.packageName, isChecked);
                    applyFilter();
                }
            });

            convertView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openAppNotificationSettings(item.packageName);
                }
            });

            return convertView;
        }
    }

    private static class ViewHolder {
        ImageView icon;
        TextView name;
        TextView sub;
        Switch sw;
    }
}
