# Tắt Tiếng Thông Báo (TurnOffSoundNoti)

Ứng dụng Android nhỏ gọn giúp **tắt âm thanh toàn bộ thông báo** nhưng **vẫn hiển thị thông báo trên màn hình** và **vẫn đổ chuông điện thoại + báo thức bình thường** — đặc biệt hữu ích cho máy Xiaomi (MIUI / HyperOS) nơi thanh âm lượng chuông điện thoại và thông báo bị gộp chung.

## Tính năng chính

- **Công tắc tổng ON / OFF (Chế độ Im lặng thông báo):**
  - Sử dụng `NotificationManager.Policy` của Android để cho phép **cuộc gọi điện thoại từ tất cả mọi người** (`PRIORITY_SENDERS_ANY`), **báo thức**, và **media** (YouTube, nhạc…).
  - Đặt `suppressedVisualEffects = 0` nên mọi thông báo vẫn hiển thị đầy đủ trên màn hình khóa & thanh trạng thái, chỉ tắt tiếng.
- **Quét nhanh & bật/tắt âm thanh theo từng ứng dụng:**
  - Tự động quét danh sách ứng dụng cài trên máy kèm đếm số thông báo từng app.
  - Mặc định mọi app ở trạng thái **OFF (Im lặng)**; gạt **ON** cho những app quan trọng muốn giữ tiếng thông báo (có chống lặp tiếng trong 1.5 giây).
  - Hỗ trợ tìm kiếm nhanh, lọc app có thông báo / đang bật tiếng, nút **Tắt tiếng hết**, và mở nhanh trang Cài đặt thông báo của từng app.
- **Giữ chuông cuộc gọi Zalo / Messenger:** Công tắc riêng nhận diện `Notification.CATEGORY_CALL` để không bỏ lỡ cuộc gọi VoIP.
- **Tự động bật lại sau khi khởi động máy (`BootReceiver`):** Tự khôi phục chế độ lọc và kết nối lại `NotificationListenerService` sau khi reboot.
- **Không cần Root.**

## Cấu trúc dự án

```text
turnoffsoundnoti/
├── app/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── drawable/ic_launcher.xml
│   │   └── values/
│   │       ├── strings.xml
│   │       └── styles.xml
│   └── src/com/turnoffsoundnoti/
│       ├── MainActivity.java       # Giao diện chính, quét & quản lý ON/OFF từng app
│       ├── DndController.java      # Cấu hình NotificationManager.Policy (DND)
│       ├── NotiFilterService.java  # Đếm thông báo & phát âm thanh cho app ON / cuộc gọi VoIP
│       ├── BootReceiver.java       # Tự khôi phục chế độ khi khởi động lại máy
│       └── Prefs.java              # Lưu cấu hình SharedPreferences
└── build.ps1                       # Script build APK trực tiếp bằng Android SDK (không cần Gradle)
```

## Yêu cầu & Cách build APK (Windows)

Yêu cầu đã cài **JDK 17+** và **Android SDK** (`platforms/android-33`, `build-tools/34.0.0`).

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

File APK sau khi build sẽ nằm tại `build\TurnOffSoundNoti.apk`.

## Cài đặt & Cấp quyền nhanh qua ADB

Cắm cáp USB (đã bật USB Debugging) và chạy:

```powershell
# 1. Cài đặt APK
adb install -r .\build\TurnOffSoundNoti.apk

# 2. Cấp quyền Không làm phiền (DND) & Đọc thông báo
adb shell cmd notification allow_dnd com.turnoffsoundnoti
adb shell cmd notification allow_listener com.turnoffsoundnoti/com.turnoffsoundnoti.NotiFilterService

# 3. Chống MIUI kill ngầm & cho phép tự khởi động
adb shell dumpsys deviceidle whitelist +com.turnoffsoundnoti
adb shell cmd appops set com.turnoffsoundnoti RUN_IN_BACKGROUND allow
adb shell cmd appops set com.turnoffsoundnoti RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.turnoffsoundnoti 10008 allow

# 4. Mở ứng dụng
adb shell am start -n com.turnoffsoundnoti/.MainActivity
```

> **Lưu ý trên Xiaomi MIUI:** Để đảm bảo tuyệt đối dịch vụ nền không bị dọn khi bấm xóa đa nhiệm, mở màn hình Đa nhiệm → nhấn giữ app **Tắt Tiếng Thông Báo** → bấm biểu tượng **Ổ khóa 🔒**.
