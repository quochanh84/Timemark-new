# Chuẩn bị ảnh cho TimeMark

Ứng dụng Android độc lập để chọn ảnh, chuẩn bị ảnh trong thư viện và mở TimeMark. Quy trình hiện tại gồm **Chọn ảnh → Lưu bản sao → Mở TimeMark**. Khi cần dùng ảnh trong TimeMark, chọn bản sao từ album **AnhDaChuanBi** nếu chức năng đang dùng trong TimeMark cho phép chọn ảnh.

- Ảnh ngang đúng 4:3 tự xoay 90° sang dọc. Ảnh dọc 3:4 giữ chiều hiển thị. Nút **Xoay 90°** cho phép chỉnh thêm.
- Xem trước giữ tỷ lệ và hiện toàn ảnh. Giải mã và ghi ảnh chạy trên luồng nền. Xem trước giới hạn cạnh dài 960 px, bản sao JPEG giới hạn cạnh dài 3.072 px.
- Album chứa bản sao mới. Bản sao JPEG chỉ chứa điểm ảnh đã xử lý và không giữ EXIF gốc. Ảnh gốc vẫn nằm ở vị trí đã chọn.
- APK có mã gói `dev.timemark.tools`, min API 29 và target API 36. APK build dùng khóa thử nghiệm riêng cho ứng dụng này.

## Build và kiểm tra

Cần JDK 17 trở lên, Python 3, Android SDK Platform 36 và Build Tools 35.0.0.

```sh
sdkmanager 'platforms;android-36' 'build-tools;35.0.0' 'platform-tools'
bash scripts/build.sh
```

Script chạy 9 ca kiểm thử hình học, build, ký thử nghiệm, rồi xác minh căn chỉnh và chữ ký. Kết quả nằm tại `build/TimeMark-Photo-Prep-1.0-debug.apk`. Để dùng lại khóa thử nghiệm ở máy khác, chỉ định keystore tương ứng bằng `PHOTO_PREP_TEST_KEYSTORE`. Giữ keystore ngoài Git.

GitHub Actions build APK và có job emulator API 29, 31, 36 để kiểm tra khởi động, trạng thái nút và luồng xử lý ảnh bằng ImageDecoder và MediaStore. Bài kiểm tra tạo ảnh JPEG 4:3, xác minh chiều xoay và kích thước bản sao, rồi so SHA-256 để xác nhận ảnh gốc giữ nguyên. Khi có thiết bị hoặc emulator đã kết nối qua adb, có thể chạy `bash scripts/smoke.sh`.

## Phạm vi tích hợp

TimeMark 10.0.340 được chạy như ứng dụng riêng. Phân tích Manifest chưa tìm thấy bộ lọc Intent nhận ảnh công khai. Tích hợp vào màn chụp, áp dụng mẫu TimeMark và tự về camera cần dự án nguồn 340 hoặc giao diện nhập ảnh được hỗ trợ. Kiểm thử luồng đăng nhập, chụp, đồng bộ và hiệu năng của 340 cần thiết bị ARM64 chạy APK 340.

Xem [đối chiếu các APK](APK-AUDIT.md) để biết căn cứ kỹ thuật.
