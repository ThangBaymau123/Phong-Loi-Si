# Biên dịch và phát hành

## Tạo JAR và ZIP

Cần JDK 21. Gradle Wrapper tải Gradle 8.12.1 và các phụ thuộc trong lần chạy đầu. Dữ liệu lưới, ảnh và âm thanh đã nằm trong `src/main/resources`. Quá trình biên dịch dùng trực tiếp các tệp này.

Để tạo cả gói cài, dùng thêm Python 3.10 trở lên. Chạy từ thư mục gốc chứa `gradlew`.

**Windows PowerShell**

```powershell
.\gradlew.bat --no-daemon clean stageRelease
python tools/package_release.py v1.4.0
```

**Linux và macOS**

```bash
./gradlew --no-daemon clean stageRelease
python3 tools/package_release.py v1.4.0
```

Kết quả trong `build/release/` gồm JAR đã remap, ZIP kèm Fabric API và `SHA256SUMS.txt`. Script kiểm tra số phiên bản, nội dung JAR, mixin, phụ đề, công thức, âm thanh, phiên bản Fabric API và tính toàn vẹn của ZIP. Nếu chỉ cần JAR, dùng tác vụ `clean build`.

## Chạy thử trong thế giới riêng

- Chạy `./gradlew runClient -Psmoke` hoặc `.\gradlew.bat runClient -Psmoke`. Kịch bản sẽ mở Minecraft, tạo thế giới ở `run-smoke/`, tự thao tác rồi thoát.
- Kiểm tra các dòng `PLS WALL`, `SURVIVAL REVOKED` và `CREATIVE DROP` trong `run-smoke/logs/latest.log`. Các kết quả mong đợi đều là `true`. Kiểm tra ảnh tại `run-smoke/screenshots/`.
- Nếu cần dựng video, chuyển bộ ảnh `final14-*.png` của lần chạy trước sang nơi khác trước khi chạy thử. Sau đó dùng `python tools/demo.py` với FFmpeg. Video ghép tiếng theo sự kiện mà game ghi lại.
- Luôn tạo bản phát hành bằng lệnh có `clean` và bỏ tùy chọn `-Psmoke`. Kịch bản thử và camera quay quanh nhân vật chỉ dành cho môi trường phát triển.

## Tài nguyên tùy chọn

- `tools/bake_rift.py` dùng Python, NumPy và SciPy để xử lý `art/meshy-10890f75.glb`.
- `tools/bake.py` cần GLB cánh gốc tại `art/meshy-154197b2.glb`, NumPy, Pillow, ModernGL, Node.js và meshoptimizer. GLB cánh độ phân giải cao được lưu riêng. Lưới và ảnh đã xử lý đủ để build mod.
- `tools/film_sounds.py` dùng các mốc thời gian dành riêng cho bản ghi nguồn. Công cụ này cần FFmpeg, NumPy và SciPy. `tools/sounds.py` là công cụ tổng hợp của bản cũ, xuất ra `build/legacy-sounds/`.

Các công cụ xử lý tài nguyên có thể ghi đè tệp trong mã nguồn. Kiểm tra thay đổi bằng `git diff` trước khi commit.

## GitHub Actions

Workflow chạy kiểm tra khi đẩy lên `main`, khi có pull request và khi chạy thủ công. Khi đẩy tag dạng `v*`, nó đối chiếu tag với phiên bản trong JAR rồi tạo **GitHub Release dạng nháp**. Chỉ tác vụ tạo nháp có quyền ghi nội dung. Để dùng tính năng này, kho cần bật GitHub Actions và cho phép tác vụ đó ghi nội dung.

Kiểm tra [nguồn tài nguyên](../NOTICE.md) trước khi đưa nội dung lên một kho công khai. Trạng thái nháp của Release không che mã nguồn đã đẩy lên kho công khai.

Đối với phiên bản tiếp theo, cập nhật `version` trong `build.gradle`, README, `docs/HUONG-DAN.txt` và `RELEASE_NOTES.md`. Khi đổi Fabric API, cập nhật mã SHA-256 đã xác minh trong `tools/package_release.py`. Biên dịch và kiểm thử trước khi tạo tag mới.
