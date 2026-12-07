# LTT Scan 1.2 — triển khai
1. Tạo repository PUBLIC mới `LTT-Scan` trên GitHub, nhánh main. Không đưa hồ sơ thật vào repo.
2. Giải nén ZIP, mở terminal tại thư mục chứa pubspec.yaml. `git init -b main`, `git add .`, `git commit -m "LTT Scan 1.2"`, `git remote add origin https://github.com/TEN_USER/LTT-Scan.git`, `git push -u origin main`. Repo mới nên để trống khi tạo. Nếu Git yêu cầu đăng nhập, dùng GitHub CLI hoặc Git Credential Manager.
3. Settings > Secrets and variables > Actions > New repository secret. Name: LTT_PASSWORD; Secret: mật khẩu ngẫu nhiên ít nhất 16 ký tự.
4. Actions > Cap nhat mat khau LTT Scan > Run workflow > main. Nếu lỗi quyền push, kiểm tra Settings > Actions > General và quy tắc bảo vệ nhánh. Kiểm tra control/access.json trên main; không có mật khẩu gốc.
5. Actions > Tao APK LTT Scan > Run workflow > main. Chờ xanh; tải artifact LTT-Scan-v1.2-APK, giải nén app-debug.apk. Đây là APK thử nghiệm, chưa có khóa ký phát hành ổn định.
6. Chuyển APK sang Android, cho phép cài từ nguồn này nếu được hỏi, cài và nhập mật khẩu. Lần đầu mở scanner cần mạng và Google Play Services. Quét tài liệu, chọn ảnh trong giao diện scanner, chỉnh mép và bộ lọc, hoàn tất, nhập tên PDF, lưu và chia sẻ. Tệp nằm trong vùng riêng của app; chia sẻ sang nơi lưu ngoài nếu cần giữ khi gỡ app.
7. Đổi mật khẩu: sửa secret rồi chạy lại workflow cập nhật. Không build lại. App kiểm tra mạng lúc đăng nhập và trước quét/mở danh sách; không khóa ngay phiên đang quét. Không có chế độ offline. GitHub có cache. Hash công khai có thể bị dò; APK có thể bị sửa. Không lưu tài liệu trên GitHub.
8. Kiểm thử: mật khẩu đúng/sai, đổi mật khẩu, mất mạng, hủy quét, quét 1/30 trang, ảnh nghiêng, dấu đỏ, chia sẻ PDF, tên trùng, xóa tài liệu. Không dùng hồ sơ thật trước nghiệm thu.
9. Ảnh kết quả quét thực tế của Google: https://developers.google.com/ml-kit/vision/doc-scanner#example_results . Không phải ảnh của LTT Scan.
10. Build chưa được chạy trong môi trường tạo ZIP. Nếu Actions đỏ, mở job và gửi log bước lỗi. Không có OCR văn bản hay PDF tìm kiếm. PDF theo kích thước do ML Kit tạo, không ép A4.
