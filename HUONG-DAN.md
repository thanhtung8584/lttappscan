# LTT Scan – baseline kiểm thử v1.3.2
Đây là bản hợp nhất mã nguồn cũ và bản vá nhận diện, KHÔNG phải v1.4 hoàn chỉnh. Chưa build trong môi trường này. Không có DocShadow hoặc bộ PDF mở rộng.

1. Sao lưu repository và PDF trên điện thoại. Tạo nhánh test-v132 từ main trên GitHub thanhtung8584/lttappscan.
2. Giải nén, cập nhật lib/, native/, scripts/bootstrap.py, pubspec.yaml, .github/workflows/build.yml trên nhánh test. Giữ control/access.json, LTT_PASSWORD, assets/logo.png và workflow access hiện có. Không xóa dữ liệu repo.
3. Actions → Tao APK LTT Scan → Run workflow → chọn nhánh test-v132. Nếu workflow không xuất hiện, kiểm tra workflow đã tồn tại trên nhánh mặc định.
4. Tải artifact TEST APK, giải nén, cài trên máy thử. Bản ký debug không dùng phát hành chính thức; có thể không cập nhật đè bản cũ do khác khóa ký. Không gỡ bản cũ khi chưa sao lưu.
5. Kiểm thử nhận diện giấy, cắt viền, chỉnh góc, màu mực, quét 50 trang, lưu/mở lại, mất mạng. Không phát hành nếu lỗi.

## Gate v1.4
- Xác minh repo mô hình DocShadow, trọng số, giấy phép phân phối; chuyển đổi và đối chiếu kết quả ONNX trên máy tính, rồi Android. Chỉ bật AI khi đạt chất lượng và hiệu năng; giữ ảnh gốc và bộ lọc cổ điển.
- PDF: nhập qua trình chọn file Android, giữ trang PDF gốc khi ghép/tách/xoay; cảnh báo chữ ký số, hỗ trợ undo, nhân bản, chèn trang. Chưa triển khai.
- Không OCR, không quảng cáo, không gửi hồ sơ ra ngoài. Kiểm tra lưu trữ và lưu lượng mạng thực tế.
- Mục tiêu: p95 <=3 giây/trang AI trên máy tầm trung đã xác định, 95% cắt đúng trên tập kiểm thử, 50 trang không treo. Chưa đo.
