# Kết nối thẳng Mi Band 9 — kế hoạch triển khai

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App NeuroLoop tự lấy auth key từ log Mi Fitness, tự kết nối Mi Band 9, tự cài `.rpk` và gửi khung bản đồ — không cần SDK Xiaomi hay AstroBox.

**Architecture:** Gói mới `navigation/direct/` gồm các lớp thuần Kotlin (protobuf tối giản, crypto, khung V2, gói tin, phiên, cài đặt, trích key) có unit test, cộng lớp Android mỏng (transport SPP/BLE, lưu key, `DirectBandLink`). `BandLinks.create()` chọn link thẳng khi đã có key; còn lại giữ đường SDK/stub cũ.

**Tech Stack:** Kotlin 1.8.22, coroutines 1.8.1, javax.crypto, Android Bluetooth (RFCOMM + GATT), Compose material3, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-21-miband-direct-link-design.md`

## Global Constraints

- Không thêm thư viện runtime. Không chép mã Gadgetbridge/AstroBox (AGPL) — chỉ dùng thông số ở mục 5 của spec.
- Lớp thuần Kotlin không gọi API Android (unit test chạy trên JVM với android.jar giả).
- Key chỉ lưu trên máy, mã hoá bằng Android Keystore; không log key.
- Không đổi `band-app` và `BandProtocol`.
- minSdk 24; quyền `BLUETOOTH_CONNECT` (31+), `BLUETOOTH`/`BLUETOOTH_ADMIN` (maxSdkVersion 30).

## Review Focus

1. Zip log có zip lồng / `.gz` / nhiều key (vòng tay cũ) → chọn key gần nhất, có MAC thì ưu tiên — test trong Task 6.
2. Vòng tay gửi lại gói DATA cùng seq (mất ACK) → ACK lại nhưng không xử lý trùng — test trong Task 3.
3. Khung bị cắt ngang giữa hai lần đọc socket, hoặc có rác / khung V1 phía trước → parser vẫn tách đúng — test trong Task 3.
4. Key sai → báo `AUTH_FAILED`, không treo — test với vòng tay giả lập trong Task 7.
5. Vòng tay trả `prepare_status != 0` (đã cài, hết bộ nhớ) → dừng cài, báo lý do — test trong Task 7.

---

### Task 1: Protobuf tối giản — `direct/Proto.kt`
**Produces:** `ProtoWriter` (`uint(f, Long)`, `bool`, `bytes`, `string`, `float`, `message(f, ProtoWriter)`, `toByteArray()`), `Proto.parse(ByteArray): ProtoMessage` với `uint(f): Long?`, `bytes(f)`, `string(f)`, `message(f)`, `messages(f)`, `has(f)`.
- [ ] Test `ProtoTest`: round-trip mọi kiểu; varint 300 → `AC 02`; message lồng; trường lặp.
- [ ] Code, chạy `gradlew testDevDebugUnitTest --tests '*ProtoTest'` → PASS.

### Task 2: Crypto — `direct/WearCrypto.kt`
**Produces:** `hmacSha256`, `deriveKeys(authKey, phoneNonce, deviceNonce): SessionKeys(dec, enc, decNonce, encNonce)`, `deviceSign`, `appSign`, `ccmEncrypt/ccmDecrypt(key, nonce, data, aad, tagLen)`, `ctr(key, data)` (IV = key), `parseAuthKey(String): ByteArray?`.
- [ ] Test: CCM theo NIST SP 800-38C ví dụ 1 (K=40..4F, N=10..16, A=00..07, P=20212223, tag 4 → `7162015b4dac255d`) cả mã và giải; `ctr(ctr(x)) == x`; `parseAuthKey("0x"+32hex)` ok, 31 ký tự → null; KDF tách đúng độ dài 16/16/4/4.

### Task 3: Khung V2 — `direct/WearFraming.kt`
**Produces:** `crc16Arc`, `frame(type, seq, payload)`, `SPP_VERSION_PROBE`, `sessionConfigPayload()`, `l2(channel, opcode, body)`, `FrameParser.feed(ByteArray): List<Frame(type, seq, payload)>`; hằng `TYPE_NAK/ACK/CONFIG/DATA`, `CH_PB=1`, `CH_MASS=2`, `OP_PLAIN=1`, `OP_ENC=2`.
- [ ] Test: CRC "123456789" = `0xBB3D`; probe = `BA DC FE 00 C0 03 00 00 00 00 EF`; config payload 22 byte đúng spec; parser tách khung bị cắt đôi, bỏ rác và khung V1, bỏ khung sai CRC.

### Task 4: Gói tin — `direct/WearPackets.kt`, `direct/Mass.kt`
**Produces:** builder `authVerify`, `authConfirm`, `companionDevice`, `installedList`, `prepareInstall`, `massPrepare`, `launch`, `appStatus`, `message`; reader `WearPacket(type, id, body)`, `deviceVerify`, `deviceConfirm`, `installResponse`, `installResult`, `massPrepareResponse`, `appItems`, `basicInfo`, `messageContent`; `Mass.container(file)`, `Mass.slices(container, sliceLen)`.
- [ ] Test: build→parse cho từng gói đúng số trường spec; container = 26 + n byte, CRC32 cuối khớp; slices đánh số từ 1, mỗi khúc ≤ slice−2.

### Task 5: Phiên — `direct/WearSession.kt`, `direct/WearTransport.kt` (interface)
**Produces:** `interface WearTransport { suspend fun open(onBytes, onClosed); suspend fun write(ByteArray); fun close(); val sppProbe: Boolean }`; `WearSession(transport, authKey)` với `start()`, `request(bytes, type, ids, timeoutMs): WearPacket`, `sendPb(bytes)`, `sendMass(body)`, `onPacket`, `close()`; `WearException(reason)`.
- [ ] Test (với vòng tay giả lập Task 7): xác thực thành công; ACK trùng seq không phát lại gói.

### Task 6: Trích key — `direct/AuthKeyExtractor.kt`
**Produces:** `AuthKeyExtractor.extract(InputStream, name): List<KeyCandidate(key, mac, model)>`.
- [ ] Test: zip chứa `XiaomiFit.main.log` dạng `"encryptKey": "<32hex>"`; `Transfer.device.log` dạng `token=<32hex>, ... mac`; zip lồng + `.gz`; nhiều key → key xuất hiện sau cùng đứng đầu.

### Task 7: Cài đặt + client — `direct/RpkInstaller.kt`, `direct/DirectBandClient.kt`
**Produces:** `RpkManifest.read(ByteArray): RpkInfo(packageName, versionCode)`; `RpkInstaller(session).install(rpk, onProgress): InstallOutcome`; `DirectBandClient(session, packageName)` với `refreshApp(): AppItem?`, `install`, `launch()`, `send(String): Boolean`, `onMessage`.
- [ ] Test với `FakeBand` (transport trong bộ nhớ tự xác thực, nhận cài đặt, trả danh sách app, gửi 20/6, 20/9): cài xong → `refreshApp()` thấy app; key sai → `AUTH_FAILED`; `prepare_status=2` → thất bại có lý do; 20/6 → client trả 20/7; 20/9 → `onMessage` nhận chuỗi.
- [ ] Test `RpkManifest` trên file thật `band-app/dist/*.rpk`.

### Task 8: Android — transport, cấu hình, link, giao diện
**Files:** `direct/SppTransport.kt`, `direct/BleTransport.kt`, `direct/DirectBandConfig.kt`, `direct/DirectBandLink.kt`, `map/BandLinks.kt`, `map/BandLink.kt` (thêm trạng thái), `ui/DirectBandCard.kt`, `NavigationScreen.kt`, `MapNavigationService.kt`, `BandAppPackage.kt` (monitor), `AndroidManifest.xml`.
- [ ] `BandLinks.create()` thay `BandLinkFactory.create()` ở service và monitor; service gọi `BandLinkMonitor.release()` khi bắt đầu; màn hình gọi `release()` khi ON_PAUSE.
- [ ] Thẻ "Kết nối vòng tay" 5 bước như spec mục 7; AstroBox chuyển vào "Cách khác".
- [ ] `flutter build apk --flavor dev --debug -t lib/main/main_dev.dart` thành công; toàn bộ unit test PASS.

### Task 9: Tài liệu
- [ ] Cập nhật `docs/features/mi-band-navigation.md`: phần cài đặt dùng kết nối thẳng làm đường chính, AstroBox làm phụ; luồng + giao thức + trạng thái kiểm chứng.
