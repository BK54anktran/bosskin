### Custom time clocks (`timeclock_device`) — JSON configuration

"Custom" (CUSTOM) = any device that **pushes data** to BossKin (`tcDevice.mode` = `PUSH`, type `GENERIC`) or that BossKin **polls** on a schedule (`PULL`, type `HTTP_PULL`), with the reading rules (`tcDevice.mapping`) and call settings (`tcDevice.pull`) you declare. The same configuration fits any brand: just declare the right field names, time format, headers and filters.

**Rules**
1. `tcDevice.mapping` / `tcDevice.pull` / `tcDevice.driverConfig` are **JSON objects** (not strings) following the JSON Schema below. Keys that are not in the schema are **rejected**.
2. **Never put passwords, tokens, ingest codes or API keys in the JSON as literals** — they are rejected. The user types passwords / tokens on the **Time Clocks** screen. A header that needs an API key uses a variable: `"X-Api-Key": "{password}"` or `"Authorization": "Bearer {token}"` (when `authType` is `NONE`).
3. Existing data in the pack has each secret-looking value **masked** as `********` but the **structure is kept** (header names, parameter names and keys inside the request body are still there). To keep a value, **omit the key** or send `********` back unchanged; to build a NEW device from a copy, replace `********` with the `{password}` / `{token}` variable, never with a guess.
   Headers and URL parameters (`queryParams`) are added / changed / removed one by one: a new key adds, a new value changes, `null` removes.
   A header / URL parameter with a **protected value** (listed in `lockedHeaders` / `lockedParams`) is masked as `********`; names are protected by default unless they are common harmless ones (Accept, Content-Type, from, to, page, limit...). Import never changes an existing protected row (its value and lock are kept); a NEW header / parameter is entered normally.
4. **Update = partial merge**: send only `tcDevice.id` plus the keys to change (e.g. `{"intervalSeconds": 60}`); keys you do not send are kept, including stored passwords / tokens. `null` removes a key. Headers merge by name.
5. **New devices are always created disabled.** Push devices: the user clicks "Regenerate code" to get the ingest code; the device sends it in the `X-Timeclock-Token` header (or `Authorization: Bearer <code>`) or inside the URL. A push device's mapping can read values from the **request headers** with `header:<Name>` (e.g. the employee code in header `X-Badge`). Polled devices with `authType` other than `NONE`: the user enters the password / token before it can be enabled. Changing the URL / login URL / username drops the stored password.
6. `tcDevice.vendor` = `CUSTOM` + `tcDevice.mode` (`PUSH` | `PULL`), or write `GENERIC` / `HTTP_PULL` / `ZK_ADMS` directly. `ZK_ADMS` needs only a serial, no mapping / pull. `ZK_TCP`, `WEBSOCKET`, `MQTT` can be created with `tcDevice.driverConfig` (WebSocket / MQTT also need `tcDevice.mapping`; ZK_TCP is LAN / VPN only, never expose port 4370 to the Internet); tokens / passwords / comm keys are typed by the user on the Time Clocks screen and a device with missing secrets cannot be enabled yet.
7. Ask the user how the device returns data (a real sample record, the employee-code and time field names, the time format and time zone) before writing `mapping`. Do not guess.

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
        "WEBSOCKET",
        "MQTT",
        "CUSTOM"
      ],
      "description": "CUSTOM + tcDevice.mode: PUSH -> GENERIC, PULL -> HTTP_PULL. ZK_TCP (LAN/VPN only), WEBSOCKET and MQTT need tcDevice.driverConfig (WEBSOCKET / MQTT also need tcDevice.mapping)."
    },
    "tcDevice.mode": {
      "enum": [
        "PUSH",
        "PULL",
        "STREAM"
      ],
      "description": "STREAM is only informational (WEBSOCKET / MQTT)."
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
          "$ref": "#/$defs/websocket"
        },
        {
          "$ref": "#/$defs/mqtt"
        }
      ],
      "description": "ZK_TCP / WEBSOCKET / MQTT only; never secrets (the token / password / comm key is typed by the user in the app)."
    }
  },
  "$defs": {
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

**Example — push device (PUSH)**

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

**Example — polled device (PULL)**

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

**Example — WebSocket device (token typed in the app)**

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

**Example — partial update of an existing device (everything else is kept, including the password)**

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
