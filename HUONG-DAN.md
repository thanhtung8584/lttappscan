# LTT Scan 1.4.0 RC1 – mã nguồn ứng viên kiểm thử
Không phải bản phát hành đã nghiệm thu. Không có Flutter/Android SDK tại môi trường tạo gói.

## Cập nhật GitHub
1. Giữ main và tesst-v132 nguyên trạng. Tạo nhánh test-v140 từ tesst-v132.
2. Giải nén ZIP, cập nhật đúng cấu trúc, kể cả .github/workflows/build.yml. Không xóa control/access.json hoặc thay LTT_PASSWORD. Không tải ZIP nguyên khối lên thay cho file nguồn.
3. Actions > Tao APK LTT Scan > Run workflow > test-v140. Tải artifact LTT-Scan-v1.4.0-RC1-TEST-APK khi thành công.
4. Sao lưu PDF và dữ liệu trước khi cài. APK dùng chữ ký thử nghiệm; không gỡ app cũ nếu chưa sao lưu. Không tạo GitHub Release bắt buộc cập nhật.
5. Lần đầu mở trình quét ML Kit cần Google Play Services và mạng để tải tài nguyên. Sau đó thử chế độ máy bay trong phiên đăng nhập hợp lệ.

## Thay đổi
ML Kit FULL thay camera tự xây dựng; giữ logo và màn hình đăng nhập/trang chủ. SDK có UI riêng. JPEG đầu ra được lưu cục bộ sau khi SDK trả kết quả. Không chặn xuất do cờ uncertain. Bản nháp JSON ghi qua file tạm; xuất PDF qua file tạm; lưu bản mới vào Download/LTT Scan qua MediaStore pending. Không tự chia sẻ sau khi lưu. PDFBox nhập trang PDF, không raster hóa khi ghép/xoay. 150/200/300 DPI là giới hạn cạnh dài tương ứng A4, không phóng lớn. Có nhập ảnh/PDF, nhân bản, tách bản sao từ trang chọn, xóa, xoay, sắp xếp, hoàn tác cơ bản. PDF ký số/mã hóa bị từ chối.

## Giới hạn / chưa nghiệm thu
Chưa tích hợp DocShadow riêng, chưa có dewarping chuyên biệt, chưa nén ảnh nhúng trong PDF nhập sẵn, chưa chọn nhiều trang đồng thời, chưa kiểm chứng undo ảnh đã sửa, chưa kiểm chứng bảo toàn form/annotation PDF. SDK không trả ảnh camera thô hoặc bản nháp trong khi đang quét. Chưa có kiểm thử APK, hiệu năng, mất điện, 50 trang, tương thích thiết bị. Chữ ký test không dùng phát hành chính thức. Cơ chế khóa phiên cũ được giữ, chưa sửa việc editor đang mở khi quyền bị thu hồi.

## Nghiệm thu
Kiểm tra nhận diện với giấy nhăn, hóa đơn nhiệt, dấu mộc, nền bàn; thử lưu ảnh không cắt; thử thoát app sau khi SDK trả kết quả; thử nhập PDF văn bản, ghép/xoay/tách/nhân bản, mở lại PDF và so sánh nội dung; thử 10 và 50 trang ở 200 DPI; ghi thời gian, dung lượng, RAM, lỗi. Kiểm tra PDF có chữ ký bị từ chối. Không công bố PASS trước khi đo.
