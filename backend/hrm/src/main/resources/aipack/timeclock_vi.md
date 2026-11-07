### Máy chấm công tuỳ chỉnh (`timeclock_device`) — cấu hình JSON

"Tuỳ chỉnh" (CUSTOM) = máy bất kỳ **tự đẩy dữ liệu lên** (`tcDevice.mode` = `PUSH`, loại `GENERIC`) hoặc **server gọi vào máy** theo chu kỳ (`PULL`, loại `HTTP_PULL`), với cách đọc dữ liệu (`tcDevice.mapping`) và cách gọi (`tcDevice.pull`) do bạn khai báo. Cùng một cấu hình dùng được cho mọi dòng máy: chỉ cần khai báo đúng tên trường, định dạng giờ, header, bộ lọc.

**Quy tắc**
1. Ô `tcDevice.mapping` / `tcDevice.pull` / `tcDevice.driverConfig` là **đối tượng JSON** (không phải chuỗi) theo JSON Schema bên dưới. Khoá không có trong schema bị **báo lỗi**.
2. **Không đưa mật khẩu, token, mã nhận dữ liệu hay khoá API THẬT vào JSON** (khoá trong `request`, `subscribeMessage`, `body`, header của máy đã có bị từ chối hoặc bị che); dòng header / tham số **mới** thêm vào thì nhập bình thường nhưng từ đó bị che khi xuất. Mật khẩu / token người dùng tự nhập ở màn **Máy chấm công**. Header cần khoá API thì dùng biến: `"X-Api-Key": "{password}"` hoặc `"Authorization": "Bearer {token}"` (khi `authType` = `NONE`).
3. Dữ liệu hiện có trong gói đã **che** từng giá trị bí mật bằng `********` nhưng **giữ nguyên cấu trúc** (tên header, tên tham số, khoá trong thân yêu cầu vẫn còn). Muốn giữ nguyên giá trị đó thì **bỏ khoá** hoặc để nguyên `********` khi gửi lại; muốn dựng máy MỚI từ bản sao thì thay `********` bằng biến `{password}` / `{token}`, đừng thay bằng giá trị đoán.
   Header và tham số URL (`queryParams`) thêm / sửa / xoá từng cái: khoá mới = thêm, giá trị mới = sửa, `null` = xoá.
   Header / tham số URL có **giá trị được bảo vệ** (nằm trong `lockedHeaders` / `lockedParams`) bị che bằng `********`; mặc định tên nào cũng được bảo vệ trừ các tên phổ biến không nhạy cảm (Accept, Content-Type, from, to, page, limit…). Nhập không đổi dòng đã có đang được bảo vệ (giữ nguyên giá trị và khoá); dòng MỚI thì nhập bình thường.
4. **Sửa = gộp từng phần**: chỉ gửi `tcDevice.id` + khoá cần đổi (vd. `{"intervalSeconds": 60}`); khoá không gửi được giữ nguyên, cả mật khẩu / token đã lưu. `null` = bỏ khoá. Header gộp theo tên.
5. Máy **mới luôn ở trạng thái tắt**. Máy tự đẩy lên: người dùng bấm "Tạo lại mã" để lấy mã nhận dữ liệu; máy gửi mã bằng header `X-Timeclock-Token` (hoặc `Authorization: Bearer <mã>`) hoặc đặt trong địa chỉ. Cách đọc của máy đẩy lên có thể lấy giá trị từ **header của yêu cầu** bằng `header:<Tên>` (vd. mã nhân viên ở header `X-Badge`). Máy gọi vào máy có `authType` khác `NONE`: người dùng nhập mật khẩu / token rồi mới bật được. Đổi địa chỉ / địa chỉ đăng nhập / tên đăng nhập thì mật khẩu cũ **không** đi theo.
6. `tcDevice.vendor` = `CUSTOM` + `tcDevice.mode` (`PUSH` | `PULL` | `HYBRID`), hoặc ghi thẳng `GENERIC` / `HTTP_PULL` / `ZK_ADMS`. `ZK_ADMS` chỉ cần serial, không có mapping / pull. `ZK_TCP`, `SOCKET` (TCP / UDP hỏi – đáp, cần thêm `tcDevice.mapping`), `WEBSOCKET`, `MQTT` tạo được bằng `tcDevice.driverConfig` (WebSocket / MQTT cần thêm `tcDevice.mapping`; ZK_TCP chỉ dùng trong LAN / VPN, không mở cổng 4370 ra Internet); token / mật khẩu / khoá kết nối người dùng tự nhập ở màn Máy chấm công, máy chưa đủ bí mật chưa bật được.
7. Hãy hỏi người dùng cách máy trả dữ liệu (một mẫu bản ghi thật, tên trường mã nhân viên và giờ, định dạng giờ, múi giờ) trước khi viết `mapping`. Đừng đoán.

**Hỏi người dùng trước khi viết cấu hình** (đừng đoán — mỗi hãng một khác, và BossKin chưa thử với máy thật của hãng nào):
- **Số serial** của máy (tem sau máy / menu thông tin thiết bị) nếu là máy ZKTeco đẩy dữ liệu (ADMS).
- Máy / phần mềm **đẩy** dữ liệu lên hay BossKin phải **gọi vào**? Giao thức nào (HTTP, TCP, UDP, WebSocket, MQTT)? Có **tài liệu API / giao thức của hãng** hoặc một **mẫu phản hồi thật** không? Tên trường mã nhân viên và giờ, định dạng giờ, múi giờ?
- Hãng và model **không có cột riêng**: ghi vào tên máy. Địa điểm làm việc gắn ở phân ca, không gắn vào máy.
- **Máy ZKTeco có mục Cloud Server / ADMS** (đẩy dữ liệu bằng giao thức iClock): dùng `tcDevice.vendor` = `ZK_ADMS`, chỉ cần `tcDevice.serialNo` và `tcDevice.name` — KHÔNG dùng CUSTOM. Firmware dùng giao thức PUSH đời mới (`/iclock/registry`) hiện **chưa được hỗ trợ**: nếu người dùng không chắc, bảo họ kiểm tra menu kết nối máy.
- Thông tin đăng nhập (mật khẩu, token, khoá API) **không** đưa vào JSON, kể cả trong `request` / `subscribeMessage` / `body`: dùng `{username}` / `{password}` / `{token}`; người dùng nhập giá trị thật ở màn Máy chấm công. Máy tạo từ gói luôn **tắt** và phải được bật sau khi đủ thông tin.

**JSON Schema**

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "BossKin timeclock_device row",
  "type": "object",
  "properties": {
    "tcDevice.id": {
      "type": "string",
      "description": "Id of an EXISTING device (from the current data). Present = update that device (rename-safe); absent = match by serial/name, else create."
    },
    "tcDevice.vendor": {
      "enum": [
        "ZK_ADMS",
        "GENERIC",
        "HTTP_PULL",
        "ZK_TCP",
        "SOCKET",
        "WEBSOCKET",
        "MQTT",
        "CUSTOM"
      ],
      "description": "CUSTOM + tcDevice.mode: PUSH -> GENERIC, PULL / HYBRID -> HTTP_PULL. ZK_TCP (LAN/VPN only), SOCKET, WEBSOCKET and MQTT need tcDevice.driverConfig (SOCKET / WEBSOCKET / MQTT also need tcDevice.mapping)."
    },
    "tcDevice.mode": {
      "enum": [
        "PUSH",
        "PULL",
        "HYBRID",
        "STREAM"
      ],
      "description": "STREAM is only informational (WEBSOCKET / MQTT). HYBRID = an HTTP_PULL device that ALSO accepts pushes (same mapping): it is created as HTTP_PULL, and the push token is generated by the user with 'Regenerate code' on the Time Clocks screen; exported as HYBRID once a token exists."
    },
    "tcDevice.serialNo": {
      "type": "string",
      "description": "Required only for ZK_ADMS; cannot change after creation."
    },
    "tcDevice.name": {
      "type": "string",
      "maxLength": 100
    },
    "tcDevice.active": {
      "type": "string",
      "description": "Ignored for new devices (always created disabled)."
    },
    "tcDevice.acceptFrom": {
      "type": "string",
      "format": "date"
    },
    "tcDevice.mapping": {
      "$ref": "#/$defs/mapping"
    },
    "tcDevice.pull": {
      "$ref": "#/$defs/pull"
    },
    "tcDevice.driverConfig": {
      "oneOf": [
        {
          "$ref": "#/$defs/zkTcp"
        },
        {
          "$ref": "#/$defs/socket"
        },
        {
          "$ref": "#/$defs/websocket"
        },
        {
          "$ref": "#/$defs/mqtt"
        }
      ],
      "description": "ZK_TCP / SOCKET / WEBSOCKET / MQTT only; never secrets (the token / password / comm key is typed by the user in the app)."
    }
  },
  "$defs": {
    "socket": {
      "type": "object",
      "additionalProperties": false,
      "required": [
        "host",
        "port",
        "request"
      ],
      "description": "Raw TCP / UDP request-response, the SERVER connects OUT (no inbound listener): sends ONE request, reads the reply until readUntil / connection close / timeout, then reads it with tcDevice.mapping (JSON, CSV, XML, TEXT). Requires tcDevice.mapping. Secret (typed by the user, never in this JSON): password, usable as {password} in request. Mail ports (25, 110, 143, 465, 587, 993, 995) are rejected. Do not invent a vendor protocol: ask the user for the exact request the device expects.",
      "properties": {
        "host": { "type": "string" },
        "port": { "type": "integer", "minimum": 1, "maximum": 65535 },
        "protocol": { "enum": ["TCP", "UDP"], "default": "TCP" },
        "request": { "type": "string", "maxLength": 2000, "description": "TEXT: escapes \\r \\n \\t \\\\ \\xHH and variables {from} {to} {fromEpoch} {toEpoch} {username} {password}. HEX: hexadecimal bytes (spaces allowed), no variables." },
        "requestFormat": { "enum": ["TEXT", "HEX"], "default": "TEXT" },
        "readUntil": { "type": "string", "maxLength": 32, "description": "End-of-reply marker (same escapes), e.g. \\r\\n. Empty = until the peer closes / timeout (UDP: one datagram)." },
        "maxBytes": { "type": "integer", "minimum": 64, "maximum": 1048576, "default": 262144 },
        "timeoutSeconds": { "type": "integer", "minimum": 3, "maximum": 60, "default": 10 },
        "intervalSeconds": { "type": "integer", "minimum": 30, "maximum": 86400, "default": 300 },
        "windowMinutes": { "type": "integer", "minimum": 5, "maximum": 44640, "default": 1440 },
        "placeholderFormat": { "type": "string", "default": "yyyy-MM-dd'T'HH:mm:ss" },
        "placeholderZone": { "type": "string", "default": "COMPANY" },
        "username": { "type": "string", "maxLength": 100 }
      }
    },
    "zkTcp": {
      "type": "object",
      "additionalProperties": false,
      "required": [
        "host"
      ],
      "description": "ZKTeco binary protocol, TCP 4370: LAN / VPN only, never exposed to the Internet.",
      "properties": {
        "host": {
          "type": "string"
        },
        "port": {
          "type": "integer",
          "default": 4370
        },
        "intervalSeconds": {
          "type": "integer",
          "minimum": 30,
          "maximum": 86400,
          "default": 300
        },
        "windowMinutes": {
          "type": "integer",
          "minimum": 5,
          "maximum": 44640,
          "default": 1440
        },
        "timeoutSeconds": {
          "type": "integer",
          "minimum": 3,
          "maximum": 60,
          "default": 10
        }
      }
    },
    "websocket": {
      "type": "object",
      "additionalProperties": false,
      "required": [
        "url"
      ],
      "properties": {
        "url": {
          "type": "string",
          "description": "ws:// or wss:// URL"
        },
        "authType": {
          "enum": [
            "NONE",
            "BEARER"
          ],
          "description": "BEARER needs a token typed by the user in the app (device stays pending until then)."
        },
        "pingSeconds": {
          "type": "integer",
          "minimum": 10,
          "maximum": 300,
          "default": 30
        },
        "subscribeMessage": {
          "type": "string",
          "maxLength": 2000
        },
        "headers": {
          "type": "object",
          "maxProperties": 10
        }
      }
    },
    "mqtt": {
      "type": "object",
      "additionalProperties": false,
      "required": [
        "brokerUrl",
        "topic"
      ],
      "properties": {
        "brokerUrl": {
          "type": "string",
          "description": "tcp://host[:1883] or ssl://host[:8883], no path"
        },
        "topic": {
          "type": "string",
          "maxLength": 200
        },
        "qos": {
          "enum": [
            0,
            1
          ],
          "default": 1
        },
        "keepAliveSeconds": {
          "type": "integer",
          "minimum": 10,
          "maximum": 300,
          "default": 30
        },
        "username": {
          "type": "string",
          "maxLength": 100,
          "description": "The password is typed by the user in the app."
        }
      }
    },
    "mapping": {
      "type": "object",
      "additionalProperties": false,
      "required": [
        "format",
        "codeField",
        "timeField"
      ],
      "properties": {
        "format": {
          "enum": [
            "JSON",
            "CSV",
            "QUERY",
            "XML",
            "TEXT"
          ],
          "description": "QUERY (URL/form parameters) only for push devices. XML: recordsPath = dotted path to the repeating element INCLUDING the root element name (e.g. Events.Event); fields = dotted path to a child element, @attribute (e.g. @pin, User.@id) or #text. DOCTYPE / entities are rejected. TEXT: free text, see textLayout."
        },
        "recordsPath": {
          "type": "string",
          "description": "JSON: dotted path to the array of records (empty = root)."
        },
        "codeField": {
          "type": "string",
          "description": "Employee code on the device: JSON dotted path / CSV column name or 1-based index / QUERY parameter name. PUSH devices can also use header:<Name> to read the value of an HTTP request header (e.g. header:X-Badge); the same applies to timeField, dateField, codeFallbackFields and filters.field."
        },
        "timeField": {
          "type": "string",
          "description": "Same notation as codeField."
        },
        "dateField": {
          "type": "string",
          "description": "If date and time are separate fields."
        },
        "delimiter": {
          "type": "string",
          "description": "CSV: single character, \\t or WS (whitespace)."
        },
        "hasHeader": {
          "type": "boolean",
          "description": "CSV: false -> fields are 1-based column indexes."
        },
        "textLayout": {
          "enum": [
            "KEYVALUE",
            "FIXED"
          ],
          "description": "TEXT only. KEYVALUE (default): each line holds key=value pairs separated by delimiter (WS = whitespace/tab, default), fields are the keys. FIXED: fields are 1-based character ranges 'a-b' (e.g. code '1-6', time '8-26')."
        },
        "timeFormat": {
          "type": "string",
          "description": "ISO (default) | EPOCH_S | EPOCH_MS | a pattern such as dd/MM/yyyy HH:mm:ss"
        },
        "timeZone": {
          "type": "string",
          "description": "COMPANY (default) | UTC | IANA name | +07:00"
        },
        "filters": {
          "type": "array",
          "maxItems": 5,
          "description": "Keep only records matching ALL conditions (others are skipped silently).",
          "items": {
            "type": "object",
            "required": [
              "field",
              "op"
            ],
            "properties": {
              "field": {
                "type": "string"
              },
              "op": {
                "enum": [
                  "EQ",
                  "NE",
                  "IN",
                  "NOT_IN",
                  "EXISTS",
                  "NOT_EXISTS"
                ]
              },
              "value": {
                "type": "string",
                "description": "EQ / NE"
              },
              "values": {
                "type": "array",
                "items": {
                  "type": "string"
                },
                "maxItems": 20,
                "description": "IN / NOT_IN"
              }
            }
          }
        },
        "codeFallbackFields": {
          "type": "array",
          "maxItems": 3,
          "items": {
            "type": "string"
          },
          "description": "Used when codeField is empty in a record."
        },
        "codeStripLeadingZeros": {
          "type": "boolean",
          "description": "\"00012\" -> \"12\" to match the employee's timeclock code."
        },
        "codePrefix": {
          "type": "string",
          "pattern": "^[A-Za-z0-9._-]{0,8}$"
        },
        "codeSuffix": {
          "type": "string",
          "pattern": "^[A-Za-z0-9._-]{0,8}$"
        }
      }
    },
    "pull": {
      "type": "object",
      "additionalProperties": false,
      "required": [
        "url"
      ],
      "properties": {
        "url": {
          "type": "string",
          "description": "http(s) URL; {placeholders} only in path / query, NEVER in the host or port. Do not put API keys in the URL."
        },
        "method": {
          "enum": [
            "GET",
            "POST"
          ]
        },
        "queryParams": {
          "type": "object",
          "maxProperties": 10,
          "description": "Custom URL query parameters appended after url at call time (add / change / remove one by one, like headers; null removes). Name [A-Za-z0-9_.-]{1,40}, value <= 300 chars, may use placeholders. Values for secret-looking names must use {password} / {token}.",
          "additionalProperties": {
            "type": [
              "string",
              "null"
            ]
          }
        },
        "headers": {
          "type": "object",
          "maxProperties": 10,
          "description": "Custom headers; name [A-Za-z0-9-]{1,40}, value <= 300 chars. Header values that hold secrets must use {password} or {token}, e.g. \"X-Api-Key\": \"{password}\" (the real value is typed by the user in the app). Forbidden: Host, Content-Length, Connection, Transfer-Encoding, Cookie, Proxy-Authorization, Upgrade; Authorization only when authType is NONE.",
          "additionalProperties": {
            "type": [
              "string",
              "null"
            ]
          }
        },
        "timeoutSeconds": {
          "type": "integer",
          "minimum": 5,
          "maximum": 120,
          "description": "Timeout of one HTTP request in seconds (default 20). Omit to keep the stored value."
        },
        "maxRetries": {
          "type": "integer",
          "minimum": 0,
          "maximum": 3,
          "description": "Immediate retries inside one call for transient errors only (cannot connect, timeout, HTTP 429, HTTP 5xx), waiting 1 s, 2 s, 4 s. Default 0. After a failed call the next call comes sooner than the interval (30 s, 60 s, 120 s... capped at the interval) until one succeeds."
        },
        "lockedHeaders": {
          "type": "array",
          "maxItems": 10,
          "items": { "type": "string" },
          "description": "Names of headers whose VALUE is protected (lock icon in the app): masked as ******** in the pack and never returned to the screen. The pack lists the current set; keep it as is. Import never changes an existing protected row. A NEW header may carry any literal value; an unusual name becomes protected by default unless you leave it out of this list to declare it public."
        },
        "lockedParams": {
          "type": "array",
          "maxItems": 10,
          "items": { "type": "string" },
          "description": "Same as lockedHeaders, for queryParams. Common names (from, to, page, limit, offset, format...) are public by default; any other name is protected by default."
        },
        "body": {
          "type": "string",
          "maxLength": 2000,
          "description": "POST body, may use placeholders."
        },
        "authType": {
          "enum": [
            "NONE",
            "BASIC",
            "DIGEST",
            "BEARER"
          ],
          "description": "The password / token itself is NEVER sent here: the user types it in the app."
        },
        "username": {
          "type": "string",
          "description": "BASIC / DIGEST only; no colon."
        },
        "intervalSeconds": {
          "type": "integer",
          "minimum": 30,
          "maximum": 86400,
          "description": "Sync interval (default 300)."
        },
        "windowMinutes": {
          "type": "integer",
          "minimum": 10,
          "maximum": 44640,
          "description": "How far back each call asks for data (default 1440)."
        },
        "placeholderFormat": {
          "type": "string",
          "description": "Format of {from}/{to}; default yyyy-MM-dd'T'HH:mm:ss"
        },
        "placeholderZone": {
          "type": "string"
        },
        "loginUrl": {
          "type": "string",
          "description": "Optional login call that returns a token used as {token}."
        },
        "loginMethod": {
          "enum": [
            "GET",
            "POST"
          ]
        },
        "loginBody": {
          "type": "string",
          "maxLength": 2000,
          "description": "Use {username} / {password}, never literal credentials."
        },
        "tokenPath": {
          "type": "string",
          "description": "Dotted path of the token in the login JSON response. Exactly one of tokenPath / tokenHeader."
        },
        "tokenHeader": {
          "type": "string"
        },
        "pageSize": {
          "type": "integer",
          "minimum": 1,
          "maximum": 1000
        },
        "maxPages": {
          "type": "integer",
          "minimum": 1,
          "maximum": 100
        }
      }
    }
  }
}
```

**Ví dụ — máy tự đẩy lên (PUSH)**

```json
{
  "tcDevice.vendor": "CUSTOM",
  "tcDevice.mode": "PUSH",
  "tcDevice.name": "Máy kho (đẩy qua HTTP)",
  "tcDevice.acceptFrom": "2026-11-01",
  "tcDevice.mapping": {
    "format": "JSON",
    "recordsPath": "data.records",
    "codeField": "userId",
    "timeField": "checkTime",
    "timeFormat": "yyyy-MM-dd HH:mm:ss",
    "filters": [
      {
        "field": "eventType",
        "op": "IN",
        "values": [
          "IN",
          "OUT"
        ]
      }
    ],
    "codeStripLeadingZeros": true
  }
}
```

**Ví dụ — server gọi vào máy (PULL)**

```json
{
  "tcDevice.vendor": "CUSTOM",
  "tcDevice.mode": "PULL",
  "tcDevice.name": "Máy văn phòng (gọi vào máy)",
  "tcDevice.acceptFrom": "2026-11-01",
  "tcDevice.mapping": {
    "format": "JSON",
    "recordsPath": "records",
    "codeField": "employeeNo",
    "timeField": "time",
    "timeFormat": "ISO"
  },
  "tcDevice.pull": {
    "url": "https://192.168.1.50/api/events?from={from}&to={to}",
    "method": "GET",
    "authType": "BEARER",
    "headers": {
      "Accept": "application/json",
      "X-Api-Key": "{password}"
    },
    "queryParams": {
      "limit": "500",
      "deviceId": "A1"
    },
    "intervalSeconds": 120,
    "windowMinutes": 1440
  }
}
```

**Ví dụ — máy WebSocket (token nhập tay trong app)**

```json
{
  "tcDevice.vendor": "WEBSOCKET",
  "tcDevice.name": "Máy WebSocket",
  "tcDevice.mapping": {
    "format": "JSON",
    "codeField": "userId",
    "timeField": "time",
    "timeFormat": "ISO"
  },
  "tcDevice.driverConfig": {
    "url": "wss://clock.example.com/events",
    "authType": "BEARER",
    "pingSeconds": 30
  }
}
```


**Ví dụ — máy gọi vào có thêm đường đẩy (HYBRID)** (mã đẩy do người dùng tạo bằng nút "Tạo lại mã" ở màn hình, không đi qua JSON)

```json
{
  "tcDevice.vendor": "CUSTOM",
  "tcDevice.mode": "HYBRID",
  "tcDevice.name": "Máy cổng (gọi vào + đẩy)",
  "tcDevice.acceptFrom": "2026-11-01",
  "tcDevice.mapping": {
    "format": "JSON",
    "recordsPath": "events",
    "codeField": "who",
    "timeField": "at",
    "timeFormat": "ISO"
  },
  "tcDevice.pull": {
    "url": "https://clock.example.test/api/events?from={from}&to={to}",
    "intervalSeconds": 300,
    "timeoutSeconds": 15,
    "maxRetries": 2
  }
}
```

**Ví dụ — TCP / UDP hỏi – đáp (SOCKET)** (chỉ dùng khi người dùng đã cho biết CHÍNH XÁC lệnh thiết bị chấp nhận và dạng phản hồi; đừng tự đặt lệnh)

```json
{
  "tcDevice.vendor": "SOCKET",
  "tcDevice.name": "Máy văn phòng (TCP)",
  "tcDevice.acceptFrom": "2026-11-01",
  "tcDevice.driverConfig": {
    "host": "clock.example.test",
    "port": 7000,
    "protocol": "TCP",
    "request": "GET_EVENTS {from} {to}\\r\\n",
    "readUntil": "\\r\\n",
    "placeholderFormat": "yyyyMMddHHmmss",
    "timeoutSeconds": 10
  },
  "tcDevice.mapping": {
    "format": "TEXT",
    "textLayout": "KEYVALUE",
    "delimiter": ";",
    "codeField": "pin",
    "timeField": "time",
    "timeFormat": "yyyy-MM-dd HH:mm:ss"
  }
}
```

**Ví dụ — dữ liệu XML** (`recordsPath` gồm tên phần tử gốc; `@pin` là thuộc tính của phần tử bản ghi)

```json
{
  "tcDevice.vendor": "CUSTOM",
  "tcDevice.mode": "PUSH",
  "tcDevice.name": "Phần mềm gửi XML",
  "tcDevice.acceptFrom": "2026-11-01",
  "tcDevice.mapping": {
    "format": "XML",
    "recordsPath": "Events.Event",
    "codeField": "@pin",
    "timeField": "Time",
    "timeFormat": "yyyy-MM-dd HH:mm:ss"
  }
}
```

**Ví dụ — văn bản cột cố định** (mỗi dòng: mã ở ký tự 1–6, ngày giờ ở ký tự 8–26)

```json
{
  "tcDevice.vendor": "CUSTOM",
  "tcDevice.mode": "PUSH",
  "tcDevice.name": "Máy xuất văn bản cố định",
  "tcDevice.acceptFrom": "2026-11-01",
  "tcDevice.mapping": {
    "format": "TEXT",
    "textLayout": "FIXED",
    "codeField": "1-6",
    "timeField": "8-26",
    "timeFormat": "yyyy-MM-dd HH:mm:ss"
  }
}
```

**Ví dụ — sửa một phần máy đã có (giữ nguyên mọi thứ khác, kể cả mật khẩu)**

```json
{
  "tcDevice.id": "17",
  "tcDevice.pull": {
    "intervalSeconds": 60,
    "headers": {
      "X-Tenant": "acme",
      "Accept": null
    },
    "queryParams": {
      "limit": "1000",
      "deviceId": null
    }
  }
}
```
