# Phong Lôi Sí

**Minecraft Java 1.21.1 · Fabric · Java 21**

Bay theo hướng nhìn, tăng tốc giữa những vệt sét và dịch chuyển qua hai vết nứt thời không. Phong Lôi Sí là mod lấy cảm hứng từ đôi cánh của Hàn Lập trong *Phàm Nhân Tu Tiên*.

![Đôi cánh Phong Lôi Sí khi lượn qua biển lúc hoàng hôn](docs/phi-hanh.png)

[Hướng dẫn chơi](docs/HUONG-DAN.txt) · [Ghi chú v1.4.0](RELEASE_NOTES.md) · [Biên dịch và kiểm thử](docs/BUILD.md) · [Nguồn tài nguyên](NOTICE.md)

## Cài đặt

1. Dùng Java 21 và [Fabric Loader](https://fabricmc.net/use/installer/) từ 0.16.14 cho Minecraft **1.21.1**.
2. Trong **Releases**, chọn một trong hai gói dưới đây. Thoát game và gỡ JAR Phong Lôi Sí cũ khỏi thư mục `mods` trước khi nâng cấp.
3. Khởi động hồ sơ Fabric. Khi chơi nhiều người, cài cùng phiên bản mod và Fabric API trên cả máy khách và máy chủ.

| Tệp | Cách dùng |
| --- | --- |
| `Phong-Loi-Si-1.4.0-Fabric-1.21.1.zip` | Giải nén và chép hai tệp trong `mods` vào thư mục mod của hồ sơ chơi. Gói kèm Fabric API 0.116.19+1.21.1. |
| `phong-loi-si-1.4.0+mc1.21.1.jar` | Chép vào `mods` nếu đã có [Fabric API](https://modrinth.com/mod/fabric-api) tương thích. |

## Chuyến bay đầu tiên

Tìm **Phong Lôi Sí** trong nhóm Công cụ ở chế độ Sáng tạo, hoặc dùng lệnh bên dưới nếu có quyền.

```mcfunction
/give @s phongloisi:phong_loi_si
```

Để chế tạo trong Sinh tồn, xếp nguyên liệu theo đúng thứ tự trên bàn chế tạo.

| Trái | Giữa | Phải |
| --- | --- | --- |
| Lông chim | Màng da Phantom | Lông chim |
| Trái tim biển | Cánh cứng Elytra | Trái tim biển |
| Mảnh thạch anh tím | Cột thu lôi | Mảnh thạch anh tím |

Nhấn **H** để trang bị cánh, **G** để cất cánh và **F5** để xem nhân vật từ bên ngoài. Giữ **W** để bay tới, rê chuột để đổi hướng. Khi muốn đáp, thả **W** và **Shift**, nhấn **S** để hãm rồi giữ **C** đến khi chân chạm đất.

> **Lưu ý khi bay cao**
>
> Thu cánh bằng **H** sẽ dừng đà bay và khiến nhân vật rơi ngay. Trong Sinh tồn, bạn có thể chịu sát thương khi rơi.

## Phím mặc định

| Phím | Thao tác |
| --- | --- |
| **H** | Gọi hoặc thu cánh. Cánh đổi chỗ với giáp ngực nếu có thể. |
| **G** | Bật hoặc tắt phi hành. Trên đất, nhân vật nhún lấy đà trước khi bật lên. |
| **W** · **A/D** | Bay tới và lách ngang. Giữ **Ctrl** khi bay tới để tăng lực đẩy. |
| **Shift** | Tăng tốc theo hướng nhìn, kể cả khi đang lơ lửng. Dùng chung phím cúi người của Minecraft. |
| **S** | Phanh. Thao tác này được ưu tiên khi đang tăng tốc. |
| **Space** · **C** | Bay lên hoặc hạ thấp. |
| **V** | Phong Độn, lướt nhanh theo hướng nhìn. Hồi sau 1,6 giây. |
| **R** | Lôi Độn, dịch chuyển tối đa 24 khối. Có 3 lượt, hồi 1 lượt mỗi 3 giây. |

| Tăng tốc | Lôi Độn |
| --- | --- |
| ![Vòng điện và vệt sét khi tăng tốc](docs/tang-toc.png) | ![Vết nứt tím ở nơi đi và vết nứt xanh ở nơi đến](docs/loi-don.png) |

Khi dùng **R**, máy chủ kiểm tra đường đi và dừng trước vật cản hoặc chất lỏng. Hai vết nứt hiện khoảng 1,7 giây, kể cả trên không. Hiệu ứng không phá khối. Bật **Ẩn ánh chớp** trong Trợ năng để ẩn sét và vết nứt tùy biến.

Đổi phím trong **Tùy chọn → Điều khiển → Phím → Phong Lôi Sí**. Âm lượng hiệu ứng thuộc nhóm **Người chơi**.

## Biên dịch nhanh

Dùng JDK 21 và Gradle Wrapper đi kèm. Chạy `./gradlew clean build` trên Linux hoặc macOS, hoặc `.\gradlew.bat clean build` trong PowerShell. JAR nằm ở `build/libs/`. [Hướng dẫn cho người phát triển](docs/BUILD.md) mô tả cách tạo gói cài, chạy thử và tạo bản phát hành nháp.

Dự án do người hâm mộ thực hiện, độc lập với Mojang, Microsoft và đơn vị sản xuất phim.
