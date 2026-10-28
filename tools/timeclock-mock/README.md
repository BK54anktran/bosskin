# Máy chấm công giả (thử Bosskin không cần máy thật)

`mock_timeclock.py` — Python 3.8+, **không cần cài gói nào**. Ba chế độ, đúng hai cách nhận dữ liệu của Bosskin:

| Chế độ | Giả lập | Chiều | Việc cần có trong Bosskin |
|---|---|---|---|
| `adms` | máy ZKTeco đẩy ATTLOG (ADMS / iClock) | máy → server | khai báo máy loại ZKTeco với số serial `--sn` |
| `push` | máy / phần mềm đẩy JSON, CSV hoặc tham số URL | máy → server | máy loại HTTP (lấy "Địa chỉ nhận dữ liệu") + cách đọc dữ liệu khớp |
| `serve` | máy có API HTTP cho server gọi vào | server → máy | máy loại "server gọi vào máy" trỏ tới `http://127.0.0.1:9100/…` |

`push` và `serve` tuỳ biến được **không cần sửa code**: `--records-path`, `--code-field`, `--time-field`, `--time-format`
(`ISO`, `EPOCH_S`, `EPOCH_MS` hoặc mẫu `strftime`), `--offset` — khớp với phần "Cách đọc dữ liệu" của Bosskin.

```bash
# máy → server (Bosskin ở :8080; nhân viên phải có "Mã chấm công" = --pin và có ca hôm đó)
python3 tools/timeclock-mock/mock_timeclock.py adms --server http://127.0.0.1:8080 --sn ZK-DEMO-0001 --pin 1001 --count 2 --gap 6 --at "2026-10-20 07:55:00"
python3 tools/timeclock-mock/mock_timeclock.py push --url http://127.0.0.1:8080/api/v1/public/timeclock/push/<MÃ BÍ MẬT> --format json --pin 1002
python3 tools/timeclock-mock/mock_timeclock.py push --url … --records-path AcsEvent.InfoList --code-field employeeNoString --time-field time --time-format EPOCH_S

# server → máy: chạy máy giả rồi bấm "Gọi ngay" trong Bosskin (script in sẵn các địa chỉ và cấu hình để điền)
python3 tools/timeclock-mock/mock_timeclock.py serve --port 9100 --pins 1001,1002
```

Gọi vào `127.0.0.1` / mạng riêng cần backend chạy với `TIMECLOCK_PULL_ALLOW_PRIVATE=true`. Giờ quẹt phải nằm trong khung chấm công
của ca và sau ngày "Nhận lượt quẹt từ" của máy, nếu không lượt bị từ chối (có lý do ở tab Lượt quẹt). Trên Windows dùng `python` thay `python3`.

## `zk_tcp_mock.py` — máy ZKTeco giả qua TCP 4370 (server gọi vào máy, loại `ZK_TCP`)

```bash
python3 tools/timeclock-mock/zk_tcp_mock.py --port 4370 --pins 1001,1002 [--password 123456] [--plain] [--fault hang|badmagic|attlog_error|drop]
```
Giờ quẹt giả cố định từ lúc bật máy giả (cách lúc bật 10, 20… phút): gọi nhiều lần vẫn trả đúng các lượt đó nên thử được chống trùng; muốn lượt mới thì tắt bật lại máy giả. Chỉ lắng nghe 127.0.0.1; backend cần `TIMECLOCK_PULL_ALLOW_PRIVATE=true`. Mô phỏng theo mô tả giao thức (kiểm thử tự động nằm ở `ZkTcpDriverTest` với máy giả Java) — **chưa đối chiếu với máy thật hay thư viện pyzk**.
