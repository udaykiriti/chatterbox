<div align="center">

# Chatterbox

**An IRC client for classic Nokia QWERTY phones.**

Runs on the E63, E71, E72, C3 and friends (Symbian S60 3rd/5th Edition and Series 40),
with end-to-end encryption and an optional TLS gateway so old phones can still reach modern IRC networks.

![platform](https://img.shields.io/badge/platform-Java_ME-orange?style=for-the-badge)
![MIDP](https://img.shields.io/badge/MIDP-2.0-blue?style=for-the-badge)
![CLDC](https://img.shields.io/badge/CLDC-1.1-green?style=for-the-badge)
![tests](https://img.shields.io/badge/tests-263_passing-brightgreen?style=for-the-badge)
![jar](https://img.shields.io/badge/JAR-<300KB-purple?style=for-the-badge)
![python](https://img.shields.io/badge/python-3.11+-yellow?style=for-the-badge)
![license](https://img.shields.io/badge/license-MIT-blue?style=for-the-badge)

[![ci](https://github.com/udaykiriti/chatterbox/actions/workflows/ci.yml/badge.svg)](https://github.com/udaykiriti/chatterbox/actions/workflows/ci.yml)
[![gateway](https://github.com/udaykiriti/chatterbox/actions/workflows/gateway-test.yml/badge.svg)](https://github.com/udaykiriti/chatterbox/actions/workflows/gateway-test.yml)
[![docs](https://github.com/udaykiriti/chatterbox/actions/workflows/docs.yml/badge.svg)](https://github.com/udaykiriti/chatterbox/actions/workflows/docs.yml)
[![boot](https://github.com/udaykiriti/chatterbox/actions/workflows/emulator-boot.yml/badge.svg)](https://github.com/udaykiriti/chatterbox/actions/workflows/emulator-boot.yml)
[![build](https://github.com/udaykiriti/chatterbox/actions/workflows/build.yml/badge.svg)](https://github.com/udaykiriti/chatterbox/actions/workflows/build.yml)

[Quick start](#quick-start) · [Install on a phone](#install-on-a-phone) · [Gateway](#gateway-tls-relay) · [Key map](#key-map) · [Security](#security) · [Docs](docs/)

</div>

---

## Why

Nokia's E-series keyboards are still some of the best ever put on a phone, but the stock
software can't talk to today's IRC networks: TLS stacks are outdated, certificate stores have
expired, and the heap is about 1 MB. Chatterbox is a full IRC client built to fit those limits.
Where the phone can't do modern TLS itself, a small Python relay does it on the phone's behalf.

## Features

| Area | What you get |
|------|--------------|
| **Network** | Multiple server profiles; TLS first, with fallback to the gateway; exponential reconnect backoff (2 s → 60 s); keepalive PING with lag display |
| **Protocol** | RFC 2812 parser, PING/PONG, PRIVMSG/NOTICE, JOIN/PART/QUIT/NICK/KICK/MODE/TOPIC, common numerics, CTCP ACTION and VERSION, IRCv3 CAP negotiation |
| **Chat** | 200-line scrollback per window, nick lists with modes (`~ & @ % +`), unread and highlight badges, private message tabs |
| **UI** | Word-wrapped chat canvas, nick colours, optional timestamps, Tab nick completion, wrap-around search, vibrate + beep on mention/PM, 4 themes (Dark / Light / High-contrast / Amber) |
| **Commands** | `/join` `/part` `/msg` `/me` `/nick` `/topic` `/quit` `/query` `/whois` `/clear` `/away` `/back` `/cycle` `/names` `/kick` `/mode` `/who` `/raw` `/e2e` `/theme` `/help` `/close` |
| **E2E encryption** | ChaCha20-Poly1305 (RFC 8439) keyed from a per-profile passphrase; `/e2e` shows a key fingerprint (`12AB CD34 EF56 78CD`) for verifying peers |
| **E2E ratchet** | Private chats use a Double Ratchet for forward secrecy from the first reply, and recover automatically if a peer restarts. Channels stay on the simpler v1 scheme |
| **Robustness** | Malformed lines never crash the client; the socket stays alive while backgrounded; QUIT is sent cleanly on exit |
| **Extras** | Local scrollback log with filter, URL detection, profile export/import, JAR under 300 KB |

---

## Quick start

You need **JDK 8 or newer**. Ant is optional: the commands below are exactly what CI runs.

```bash
git clone git@github.com:udaykiriti/chatterbox.git
cd chatterbox

# Run the test suite (263 tests, ~1 s)
ant test
```

<details>
<summary>No Ant? Run the tests with plain <code>javac</code></summary>

```bash
mkdir -p build/stub build/classes build/tests
javac -encoding UTF-8 -d build/stub $(find stub -name '*.java')
javac -encoding UTF-8 -cp build/stub -d build/classes $(find midlet/src -name '*.java')
javac -encoding UTF-8 -cp build/classes:build/stub -d build/tests $(find test/shim test/src -name '*.java')
java -cp build/classes:build/tests com.chatterbox.test.TestMain
```
</details>

### Try it in an emulator

You can boot the app on your desktop in [MicroEmulator](https://github.com/barteo/microemu)
without the Nokia SDK. The CI boot test does exactly this:

```bash
.github/emulator-boot-test.sh /tmp/cb-emu      # builds app.jar and boots it headless
java -cp /tmp/cb-emu/me.jar:/tmp/cb-emu/app.jar \
     org.microemu.app.Main com.chatterbox.ui.ChatterboxMIDlet   # opens a window
```

> [!NOTE]
> MicroEmulator runs on a desktop JVM and is more forgiving than a real handset. Use it
> to check that the app boots and the screens work, then confirm on a device or in the
> WTK / Nokia SDK emulator.

---

## Building for a device

| Tool | Version | Needed for |
|------|---------|------------|
| **JDK** | 8–21 | Compiling and tests. Device builds need a JDK 8 toolchain to target 1.3 / CLDC 1.1 |
| **Apache Ant** | 1.10+ | Build orchestration |
| **Sun WTK 2.5.2** (or Nokia S60 SDK) | — | `preverify`, `cldcapi11.jar`, `midpapi20.jar`, emulator |
| **ProGuard** | 7.x+ | Shrinking and obfuscation, which keeps the JAR under 300 KB |
| **Python** | 3.11+ | Gateway only |

```bash
export WTK_HOME=/opt/WTK2.5.2            # required for device builds
export PROGUARD_HOME=/opt/proguard7.4    # recommended

ant dist          # clean → compile → preverify → ProGuard → dist/chatterbox.jar + .jad
ant sign          # sign the JAR (needs KEYSTORE, KEY_ALIAS, KEYSTORE_PASS, KEY_PASS)
ant install-emu   # run in the WTK emulator
ant clean
```

Without `WTK_HOME`, Ant falls back to a desktop build against the stubs in `stub/`. That's
fine for tests but the result **isn't installable on a phone**.

---

## Install on a phone

Copy **both** `dist/chatterbox.jad` and `dist/chatterbox.jar`, then open the JAD on the phone.

| Method | How |
|--------|-----|
| **Memory card** | Copy both files to `E:/Others/` and open them from File Manager |
| **Bluetooth** | Send both files over OBEX and open from Inbox |
| **OTA** | Host both files with MIME types `text/vnd.sun.j2me.app-descriptor` and `application/java-archive`, then open the JAD URL in the phone's browser |
| **Nokia PC Suite** | *Install Applications*, then select the JAD |

### First run

1. On the server list, choose **Options → Add server**.
2. Fill in **Server** (e.g. `irc.libera.chat`), **Port** (`6697` for TLS, `6667` for plain), **Nick**, **Alt nick** and **Channels** (`#one,#two key`).
3. If you use the relay, also fill in **Gateway host / port / pass** (see below).
4. **Save**, then **Options → Connect**.

### Signing

Nokia S60 only grants the `ssl://` permission to JARs signed with a **trusted** certificate.
Self-signed JARs can open plain sockets but will hit "Security error" on TLS. The commercial
MIDlet certificates and Symbian Signed are effectively gone, so the practical setup is:

> [!TIP]
> Sign it yourself (or not at all) and connect **through the gateway**. The phone speaks
> plain TCP to your relay, and the relay speaks verified TLS to the IRC network.

---

## Key map

Tested layout for the Nokia E63 / E71 / E72 / C3.

| Key | Action | | Key | Action |
|-----|--------|-|-----|--------|
| **Up / Down** | Scroll history | | **1** | Nick list |
| **9 / 8** | Page up / down | | **2** | Command menu |
| **\* / Call** | Send message | | **3** | Cycle (part + rejoin) |
| **#** | Toggle input / scroll focus | | **0** | Show topic |
| **Left / Right** | Move caret | | **7** | Toggle timestamps |
| **Tab** | Nick completion (press again to cycle) | | **C / Clear** | Backspace |
| **Left softkey** | Menu | | **Right softkey** | Back / close |

---

## Gateway (TLS relay)

The gateway is a small Python asyncio server (standard library only). The phone connects to
it over plain TCP and sends a shared password; the gateway then opens a **verified TLS**
connection to the IRC server and relays traffic both ways.

```
Nokia ──plain TCP──▶ gateway (your VPS) ──TLS 1.2+──▶ irc.libera.chat:6697
```

### Run with Docker

```bash
cd gateway
docker build -t chatterbox-gateway .
docker run -d --name chatterbox-gw -p 6667:6667 \
  --read-only --cap-drop=ALL --security-opt=no-new-privileges \
  -e GATEWAY_PASSWORD="$(openssl rand -base64 32)" \
  -e GATEWAY_IRC_HOST=irc.libera.chat \
  -e GATEWAY_IRC_PORT=6697 \
  chatterbox-gateway
```

### Run with systemd

```bash
sudo useradd -r -s /bin/false gateway
sudo install -d /opt/chatterbox-gateway
sudo install -m 644 gateway/server.py /opt/chatterbox-gateway/
sudo install -m 640 -o root -g gateway gateway/deploy/chatterbox-gateway.env.example /etc/chatterbox-gateway.env
sudoedit /etc/chatterbox-gateway.env                 # set GATEWAY_PASSWORD
sudo cp gateway/deploy/chatterbox-gateway.service /etc/systemd/system/
sudo systemctl daemon-reload && sudo systemctl enable --now chatterbox-gateway
```

### Configuration

| Variable | Default | Description |
|----------|---------|-------------|
| `GATEWAY_PASSWORD` | *(required)* | Shared secret the phone sends as its first line |
| `GATEWAY_MIN_PASSWORD_LEN` | `16` | Refuse to start with a shorter password |
| `GATEWAY_LISTEN_HOST` / `_PORT` | `0.0.0.0` / `6667` | Where phones connect (plain TCP) |
| `GATEWAY_IRC_HOST` / `_PORT` | `irc.libera.chat` / `6697` | Upstream IRC server (TLS) |
| `GATEWAY_IRC_PASSWORD` | — | `PASS` sent to the IRC server |
| `GATEWAY_TLS_VERIFY` | `true` | Set `false` only for self-signed upstream certs |
| `GATEWAY_TLS_CA` | — | Pin to this CA bundle only (overrides `TLS_VERIFY`) |
| `GATEWAY_TLS_SHA256` | — | Pin the upstream certificate by SHA-256 fingerprint |
| `GATEWAY_MAX_CONN` | `100` | Total concurrent clients |
| `GATEWAY_MAX_CONN_PER_IP` | `10` | Concurrent clients per IP |
| `GATEWAY_RATE_LIMIT` | `10` | Client → IRC chunks per second (IRC → client is never throttled) |
| `GATEWAY_CONNECT_TIMEOUT` | `15` | Seconds to reach the IRC server |
| `GATEWAY_IDLE_TIMEOUT` | `300` | Close silent connections after this many seconds |
| `GATEWAY_HEALTH_HOST` / `_PORT` | `127.0.0.1` / `0` | HTTP `/healthz` endpoint (`0` = off) |
| `GATEWAY_LOG_LEVEL` | `INFO` | `DEBUG` / `INFO` / `WARNING` / `ERROR` |

Repeated authentication failures from one IP (5 within 5 minutes) are slowed down with a tarpit.

### Test it

```bash
python3 gateway/test_gateway.py
```

This starts a fake TLS ircd and checks the whole path: auth rejection, greeting relay,
PONG upstream, NICK/USER relay, PRIVMSG round trip, and `/healthz`.

---

## Security

**Threat model:** the phone is trusted, and the network is hostile (public Wi-Fi, carrier
networks, MITM). RMS storage is readable by anything with filesystem access to the device.

| Layer | Protection |
|-------|------------|
| **Transport** | Direct `ssl://` (platform-verified) or TLS 1.2+ from the gateway with optional cert pinning. **Require TLS** in Settings disables all plaintext fallback |
| **Gateway** | Shared secret of at least 16 characters, per-IP connection and rate limits, auth-failure tarpit |
| **Input** | All user-supplied IRC parameters are sanitized against protocol injection (CR/LF, spaces, colons and control characters) |
| **Stored credentials** | Passwords are XOR-obfuscated in RMS with a per-device key. This stops casual reading, **not** a determined attacker |
| **Messages** | Optional E2E encryption (ChaCha20-Poly1305 + Double Ratchet) so servers and relays see only ciphertext |

**Known limitations**

- The **gateway password crosses the phone → gateway hop in plaintext.** Only use the gateway on networks you trust, or tunnel that hop.
- **SASL PLAIN** credentials are only as safe as the transport they ride on.
- **No pinning on direct TLS:** `ssl://` uses the phone's own (often outdated) trust store.
- **DCC** is off by default. Transfers expose your IP and aren't encrypted.

Generate secrets with `openssl rand -base64 32`. More detail is in [`docs/security.md`](docs/security.md).

---

## Project layout

```
chatterbox/
├── midlet/src/com/chatterbox/
│   ├── proto/     IRC parsing and encoding, no MIDP deps, fully unit-tested
│   ├── core/      Session state, commands, events, themes
│   ├── net/       Sockets, flood control, reconnect
│   ├── rms/       Profiles, settings, local log (RecordStore)
│   ├── crypto/    ChaCha20-Poly1305, X25519, HKDF, SHA-256, Double Ratchet
│   └── ui/        LCDUI screens and the custom chat Canvas
├── test/          263 tests in 8 suites, plus a tiny JUnit 3 shim
├── stub/          MIDP/CLDC API stubs for compiling on a desktop JDK
├── gateway/       server.py, functional test, Dockerfile, systemd unit
├── docs/          MkDocs site (`make serve`)
├── .github/       CI workflows and the headless emulator boot test
└── build.xml      Ant build
```

## Continuous integration

| Workflow | What it checks |
|----------|----------------|
| **CI** | Compiles stubs, app and tests; runs all 263 tests on JDK 21; syntax-checks the gateway |
| **Gateway test** | Runs the real gateway against a fake TLS ircd |
| **Emulator boot** | Packages the app and boots it headless in MicroEmulator, which catches startup crashes |
| **Docs** | Strict `mkdocs build` |
| **Build** | Versioned JAR/JAD artifacts (version taken from tags) |

> [!NOTE]
> CI artifacts are built without `preverify` and ProGuard, so they **aren't** phone-installable.
> Make release builds locally with `ant dist` and the WTK.

---

## Manual test checklist

<details>
<summary>Before a release: emulator, device and gateway checks</summary>

**Emulator**
- [ ] `ant dist` produces `dist/chatterbox.jar` under 300 KB
- [ ] `ant test` reports 263 tests, all green
- [ ] Add server → Save → Connect → registers → auto-joins channels
- [ ] Channel messages, private messages and `/me` work in both directions
- [ ] Tab completion cycles through matching nicks
- [ ] Up/Down scroll, 9/8 page, new messages snap to the bottom
- [ ] Mention or PM triggers the badge and vibrate + beep
- [ ] `/nick`, `/topic`, `/whois`, `/part`, `/cycle` behave
- [ ] Background → resume keeps the connection
- [ ] Quit sends QUIT; settings survive a restart

**Real device**
- [ ] Wi-Fi: TLS connects, or falls back to the gateway
- [ ] 2G/3G: reconnect backoff recovers from signal loss
- [ ] Battery pull mid-chat: settings and log intact on restart
- [ ] 50+ nick list scrolls without lag
- [ ] Cyrillic, Greek and CJK nicks render correctly

**Gateway**
- [ ] Logs "Gateway listening on …" at startup
- [ ] Wrong password rejected; right password relays
- [ ] Rate limit engages around 10 msg/s
- [ ] Idle connections close after 5 minutes
- [ ] systemd restarts it after a crash

</details>

---

## Contributing

See [`CONTRIBUTING.md`](CONTRIBUTING.md). In short:

- Device code is **Java 1.3 / CLDC 1.1**: no generics, no `java.util` collections beyond
  `Vector`/`Hashtable`, no `String.split`, no `StringBuilder`, no reflection.
- Keep `proto/` and `crypto/` free of MIDP imports, and add tests for anything you change there.
- Run the tests before every commit.

## License

MIT.

---

<div align="center"><i>Built for the love of physical keyboards and IRC.</i></div>
