package com.turnoffsoundnoti;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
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

    private Switch masterSwitch;
    private Switch voipSwitch;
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

    private GradientDrawable roundedBg(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F4F6F9"));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor("#1565C0"));
        header.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("Tắt Tiếng Thông Báo");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Chuông điện thoại vẫn kêu • Thông báo vẫn hiện nhưng im tiếng");
        subtitle.setTextColor(Color.parseColor("#BBDEFB"));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        header.addView(subtitle);
        root.addView(header);

        // Permission banner (hidden when permissions granted)
        permBanner = new LinearLayout(this);
        permBanner.setOrientation(LinearLayout.VERTICAL);
        permBanner.setBackground(roundedBg(Color.parseColor("#FFF3E0"), 10));
        permBanner.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams permLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        permLp.setMargins(dp(12), dp(10), dp(12), 0);
        permBanner.setLayoutParams(permLp);
        permBanner.setVisibility(View.GONE);
        root.addView(permBanner);

        // Master control card
        LinearLayout masterCard = new LinearLayout(this);
        masterCard.setOrientation(LinearLayout.VERTICAL);
        masterCard.setBackground(roundedBg(Color.WHITE, 12));
        masterCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(dp(12), dp(10), dp(12), dp(8));
        masterCard.setLayoutParams(cardLp);
        masterCard.setElevation(dp(2));

        LinearLayout masterRow = new LinearLayout(this);
        masterRow.setOrientation(LinearLayout.HORIZONTAL);
        masterRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout masterTextCol = new LinearLayout(this);
        masterTextCol.setOrientation(LinearLayout.VERTICAL);
        masterTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView masterLabel = new TextView(this);
        masterLabel.setText("Chế độ Im lặng thông báo");
        masterLabel.setTextColor(Color.parseColor("#1A1A1A"));
        masterLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        masterLabel.setTypeface(Typeface.DEFAULT_BOLD);
        masterTextCol.addView(masterLabel);

        statusText = new TextView(this);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusText.setPadding(0, dp(2), dp(8), 0);
        masterTextCol.addView(statusText);

        masterSwitch = new Switch(this);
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

        // Divider
        View div = new View(this);
        div.setBackgroundColor(Color.parseColor("#EEEEEE"));
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.setMargins(0, dp(10), 0, dp(8));
        div.setLayoutParams(divLp);
        masterCard.addView(div);

        // VoIP row
        LinearLayout voipRow = new LinearLayout(this);
        voipRow.setOrientation(LinearLayout.HORIZONTAL);
        voipRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView voipLabel = new TextView(this);
        voipLabel.setText("Phát thêm chuông phụ cho cuộc gọi VoIP (chỉ bật nếu Zalo/Mess bị mất chuông)");
        voipLabel.setTextColor(Color.parseColor("#333333"));
        voipLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        voipLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        voipSwitch = new Switch(this);
        voipSwitch.setChecked(Prefs.isVoipCallsAllowed(this));
        voipSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                Prefs.setVoipCallsAllowed(MainActivity.this, isChecked);
                if (!isChecked) {
                    NotiFilterService.stopAllSounds();
                }
            }
        });
        voipRow.addView(voipLabel);
        voipRow.addView(voipSwitch);
        masterCard.addView(voipRow);

        root.addView(masterCard);

        // Search & Quick actions
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(dp(12), 0, dp(12), dp(6));

        searchInput = new EditText(this);
        searchInput.setHint("Tìm nhanh ứng dụng (Zalo, Shopee, Facebook...)");
        searchInput.setSingleLine(true);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        searchInput.setBackground(roundedBg(Color.WHITE, 10));
        searchInput.setPadding(dp(12), dp(10), dp(12), dp(10));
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

        Button muteAllBtn = makeActionBtn("Tắt tiếng hết", "#E53935");
        muteAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.clearAllAllowed(MainActivity.this);
                for (AppItem item : allApps) item.soundAllowed = false;
                applyFilter();
                Toast.makeText(MainActivity.this, "Đã gạt OFF tất cả app (chỉ chuông điện thoại kêu)", Toast.LENGTH_SHORT).show();
            }
        });

        filterBtn = makeActionBtn("Lọc: Tất cả", "#1E88E5");
        filterBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onlyNotiOrAllowed = !onlyNotiOrAllowed;
                filterBtn.setText(onlyNotiOrAllowed ? "Lọc: Có TB / ON" : "Lọc: Tất cả");
                applyFilter();
            }
        });

        Button rescanBtn = makeActionBtn("Quét lại", "#43A047");
        rescanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                scanApps();
            }
        });

        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(36), 1f);
        b1.rightMargin = dp(6);
        muteAllBtn.setLayoutParams(b1);

        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(36), 1f);
        b2.rightMargin = dp(6);
        filterBtn.setLayoutParams(b2);

        LinearLayout.LayoutParams b3 = new LinearLayout.LayoutParams(0, dp(36), 0.8f);
        rescanBtn.setLayoutParams(b3);

        btnRow.addView(muteAllBtn);
        btnRow.addView(filterBtn);
        btnRow.addView(rescanBtn);
        controls.addView(btnRow);

        countSummaryText = new TextView(this);
        countSummaryText.setText("Đang quét danh sách ứng dụng...");
        countSummaryText.setTextColor(Color.parseColor("#616161"));
        countSummaryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        countSummaryText.setPadding(dp(2), dp(6), 0, dp(2));
        controls.addView(countSummaryText);

        root.addView(controls);

        // App list
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(dp(6));
        listView.setPadding(dp(12), 0, dp(12), dp(12));
        listView.setClipToPadding(false);
        listView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        adapter = new AppListAdapter();
        listView.setAdapter(adapter);
        root.addView(listView);

        setContentView(root);
    }

    private Button makeActionBtn(String text, String hexColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setBackground(roundedBg(Color.parseColor(hexColor), 8));
        b.setPadding(dp(6), 0, dp(6), 0);
        return b;
    }

    private void refreshStatusUi() {
        boolean hasPolicy = DndController.hasPolicyAccess(this);
        boolean hasListener = DndController.hasListenerAccess(this);

        permBanner.removeAllViews();
        if (!hasPolicy || !hasListener) {
            permBanner.setVisibility(View.VISIBLE);
            TextView warn = new TextView(this);
            warn.setText("Cần cấp quyền để app hoạt động:");
            warn.setTextColor(Color.parseColor("#E65100"));
            warn.setTypeface(Typeface.DEFAULT_BOLD);
            warn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            permBanner.addView(warn);

            if (!hasPolicy) {
                Button b = makeActionBtn("1. Cấp quyền Không làm phiền (DND)", "#EF6C00");
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
                lp.topMargin = dp(6);
                b.setLayoutParams(lp);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    }
                });
                permBanner.addView(b);
            }
            if (!hasListener) {
                Button b = makeActionBtn("2. Cấp quyền Đọc thông báo", "#FB8C00");
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
                lp.topMargin = dp(6);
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

        if (active) {
            statusText.setText("ĐANG BẬT • Chỉ chuông điện thoại, báo thức & app gạt ON mới kêu");
            statusText.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            statusText.setText("ĐANG TẮT • Mọi thông báo đang kêu như bình thường");
            statusText.setTextColor(Color.parseColor("#757575"));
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
                row.setBackground(roundedBg(Color.WHITE, 10));
                row.setPadding(dp(12), dp(10), dp(12), dp(10));

                ImageView icon = new ImageView(MainActivity.this);
                LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(40), dp(40));
                iconLp.rightMargin = dp(12);
                icon.setLayoutParams(iconLp);

                LinearLayout textCol = new LinearLayout(MainActivity.this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView name = new TextView(MainActivity.this);
                name.setTextColor(Color.parseColor("#212121"));
                name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                name.setTypeface(Typeface.DEFAULT_BOLD);
                name.setSingleLine(true);

                TextView sub = new TextView(MainActivity.this);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                sub.setSingleLine(true);

                textCol.addView(name);
                textCol.addView(sub);

                Switch sw = new Switch(MainActivity.this);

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
            vh.icon.setImageDrawable(item.icon);
            vh.name.setText(item.label);

            StringBuilder sb = new StringBuilder();
            sb.append(item.soundAllowed ? "ON (Được phép kêu)" : "OFF (Im lặng)");
            if (item.hasActiveNoti) sb.append(" • Đang có TB");
            if (item.notiCount > 0) sb.append(" • ").append(item.notiCount).append(" TB");
            vh.sub.setText(sb.toString());
            vh.sub.setTextColor(item.soundAllowed ? Color.parseColor("#1565C0") : Color.parseColor("#757575"));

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
