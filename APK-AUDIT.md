# Đối chiếu các APK TimeMark và xCam

Kiểm tra tĩnh dựa trên ZIP, AndroidManifest.xml, bảng lớp của DEX và chữ ký APK. Số lượng DEX dưới đây đếm các tệp ở cấp gốc.

| Tệp | Gói và phiên bản | Min / target API | DEX | Thư viện native | Chữ ký xác minh |
| --- | --- | --- | ---: | --- | --- |
| TimeMark-260-FK-TQH-TM-3IN1-VienSang.apk | com.oceangalaxy.camera.new · v10.0.260 | 28 / 29 | 2 | ARM64, ARM 32-bit | v2 |
| origin(1).apk | com.oceangalaxy.camera.new · v10.0.260 | 26 / 29 | 11 | ARM64, ARM 32-bit | v2 |
| Timemark_v10.0.340_apks.apk | com.oceangalaxy.camera.new · v10.0.340 | 26 / 36 | 9 | ARM64 | v2, v3 |
| xCam-4x3-WaitImported-test.apk | com.hazbu.xcam · 1.2 | 28 / 36 | 1 | — | v2 |
| manager-v1.0.9-833-release(1).apk | top.nkbe.npatch · 1.0.9 | 28 / 37 | 1 | — | v3 |

1. Bản 260 đã vá chứa APK gốc trong `assets/npatch/origin.apk`. SHA-256 trùng khớp với `origin(1).apk`. Module xCam nhúng có versionCode 16, còn file xCam thử nghiệm có versionCode 12 và SHA-256 khác. Hai APK xCam cần được xem là hai build khác nhau.
2. Launcher `com.xhey.xcamera.ui.camera.picNew.PreviewActivity` tồn tại trong DEX của 260 gốc và 340. Bản 340 bổ sung các lớp về checklist và xem trước ảnh. Tên activity chung chưa xác nhận tương thích vòng đời, tài nguyên hay xử lý ảnh giữa hai phiên bản. DEX xCam thử nghiệm có các lớp ImportOrientation, AsyncPhoto và PhotoHandoff, nên tự xoay, xử lý nền và chuyển luồng ảnh là các phần riêng.
3. Manifest 340 có khai báo truy vấn ứng dụng hỗ trợ `ACTION_SEND` cho PDF. Kiểm tra các intent filter của 340 chưa phát hiện điểm nhận `ACTION_SEND` ảnh để nhập từ ứng dụng khác. Bản đồng hành dùng API hệ thống để lưu vào thư viện rồi mở launcher TimeMark.
4. Chứng thư ký của hai bản 260 giống nhau. Chứng thư ký hiện tại của 340 khác 260. `apksigner` xác minh tính nhất quán của từng APK. Kết quả không xác nhận khả năng cài đè từ 260 lên 340 hoặc xuất xứ của từng APK. Kiểm tra lineage của APK 340 bằng apksigner không tìm thấy chuỗi xoay khóa hợp lệ.
5. APK 340 được cung cấp dưới dạng một ZIP APK có Manifest, DEX và thư viện ARM64 ở cấp gốc. Tên tệp chứa `apks`. Cần kiểm tra cài đặt trên ARM64 để xác nhận các phụ thuộc theo thiết bị và luồng ứng dụng.
