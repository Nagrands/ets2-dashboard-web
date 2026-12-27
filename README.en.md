# ETS2 Dashboard Web

[Русский](README.md) · **English**

[![Release](https://img.shields.io/github/v/release/Nagrands/ets2-dashboard-web?style=for-the-badge&label=Release&logo=github&logoColor=white&labelColor=142638&color=087F73)](https://github.com/Nagrands/ets2-dashboard-web/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Nagrands/ets2-dashboard-web/ets2-dashboard-web-windows-x64.zip?style=for-the-badge&label=Downloads&logo=github&logoColor=white&labelColor=142638&displayAssetName=false&color=126AA5)](https://github.com/Nagrands/ets2-dashboard-web/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/Nagrands/ets2-dashboard-web/windows.yml?style=for-the-badge&label=Build&logo=githubactions&logoColor=white&labelColor=142638&branch=main)](https://github.com/Nagrands/ets2-dashboard-web/actions/workflows/windows.yml)

[![Download the latest version for Windows x64 (ZIP)](html/images/download-en.svg)](https://github.com/Nagrands/ets2-dashboard-web/releases/latest/download/ets2-dashboard-web-windows-x64.zip)

Windows 10 / 11 · ZIP · [Release notes](https://github.com/Nagrands/ets2-dashboard-web/releases/latest)

A truck instrument cluster on your **phone or tablet** for **Euro Truck Simulator 2 (ETS2)** and **American Truck Simulator (ATS)**, with **virtual physical buttons** that control the game on your PC: parking brake, hazard lights, windshield wipers, trailer coupling, engine Start/Stop and OK.

The dashboard opens right in the browser (no app to install) and adapts to the screen: portrait, landscape, phone, tablet or monitor.

Russian is the default. Choose **English** in the top bar and independently under **Язык → English** in Windows. Each browser remembers the last panel and language for this address. Use **Resume** to open the last panel again. The Windows application saves its language and theme to `config/settings.json`.

Choose a category or open All brands. Hover over the magnifying glass, tap it or focus it with Tab to search by dashboard name or brand, for example **MAN TGX**. Tap ☆ on a card to save it to your favorites. The Favorites filter shows only saved dashboards. Favorites are local to this browser, address and port. On supported browsers, use the button next to the language selector on an open dashboard to enter or exit fullscreen.

The browser and Windows app group dashboards by category and truck brand. Select a brand row to collapse or expand it. All groups start expanded. Each browser and the Windows app remember their own choices. Search temporarily expands matching groups until you clear the query.

Use the arrow tab at the screen edge to hide or restore truck controls across all dashboards in this browser at the current address and port. In Premium Digital, pages containing only controls temporarily disappear. Mixed pages keep their instruments. The editor always shows the full layout.

Premium Digital replaces Digital, Twin gauges and Touch controls. Old links open Premium Digital. Favorites merge separately in Windows and each browser. ATS uses mph, °F and psi.

Choose a dashboard under **Modern** or open an original skin under **Classic**. Switch panels from the top bar. On dashboards with a combined Ignition button, tap for Q or hold for 700 ms for E.

### Premium Digital

![Premium Digital dashboard](html/skins/premium-digital/dashboard.en.jpg)

The main page combines speed, RPM, fuel, route and eight controls. Your customized pages follow it.

Choose the widget color and display in the editor. Drag the lower right corner to resize. Use Undo and Redo before saving. If space runs out, shrink a widget or create a page. On smaller screens use “1/2 ›” to cycle through temporary sections. The original layout returns when space permits.

New Windows commands appear in the widget library. To reassign a disabled button after a command is removed, select it in the editor and choose Replace.

 Select **Edit**, then tap a widget. Pick a size from S to XL, drag the dotted handle or use the arrows. Use the plus sign next to the tabs to create a page and **＋ Widget** to add instruments or buttons. Use **Page** to rename, duplicate, move or delete a page or restore the default set.

Each page shares its widgets across both orientations. Rotate your device to customize their order and sizes. **Done** saves the entire draft in this browser. **Cancel** or a reload discards unsaved edits. Commands are disabled during editing. In driving mode, each of the eight buttons, including separate ignition and engine controls, takes a single tap.

Use **Alerts** to configure warnings independently of visible widgets. Tap the warning with a counter to see all active messages. The route progress estimate starts at the first known distance. This browser remembers it for the current job. Detours can lower the percentage. Matching a job by route, freight and deadline is approximate.

---

## Contents

- [Supported systems](#supported-systems)
- [How it works](#how-it-works)
- [Installation and first run](#installation-and-first-run)
- [Mapping the buttons to your in-game keys](#mapping-the-buttons-to-your-in-game-keys)
- [Other settings](#other-settings)
- [Command-line options](#command-line-options)
- [Troubleshooting](#troubleshooting)
- [API](#api)
- [Building from source](#building-from-source)
- [Creating a skin](#creating-a-skin)
- [License and credits](#license-and-credits)

---

## Supported systems

| Where | Supported | Notes |
|---|---|---|
| **Gaming PC (server)** | **Windows 10 and Windows 11, 64-bit** | The program reads the game's memory and simulates the keyboard using Windows-only features. |
| PC running Linux or macOS | ❌ No | The telemetry plugin and the key simulation only exist for Windows. This includes the native Linux/macOS versions of ETS2/ATS. |
| 32-bit Windows / Windows 7 or 8 | ❌ Not supported | The executable ships a 64-bit Java 21. |
| **Games** | ETS2 and ATS, 64-bit Windows version (Steam or other install) | |
| **Dashboard device (client)** | Any modern browser | Android (Chrome), iPhone/iPad (Safari), PC or laptop (Chrome, Edge, Firefox). |

The dashboard device and the gaming PC must be **on the same local network** (same Wi-Fi/router).

---

## How it works

```
 ┌─────────────── Windows PC ───────────────┐          ┌──── phone / tablet ──────┐
 │                                          │          │                          │
 │  ETS2 / ATS                              │          │   browser                │
 │    └─ telemetry plugin (DLL)             │          │    ├─ dashboard (SVG)    │
 │         │ shared memory                  │  Wi-Fi   │    └─ button bar         │
 │         ▼                                │◄────────►│                          │
 │  ets2-dashboard-web.exe  (port 25555)       │          └──────────────────────────┘
 │    ├─ reads telemetry, sends it to the   │
 │    │  dashboard                          │
 │    └─ receives button taps and presses   │
 │       the matching key in the game       │
 └──────────────────────────────────────────┘
```

1. **Telemetry plugin.** A DLL installed in the game folder publishes the truck data to a Windows shared-memory area every frame: speed, RPM, gear, fuel, lights, warnings, cargo, navigation, etc.
2. **Server (`ets2-dashboard-web.exe`).** Reads that memory, converts it to JSON and delivers it to the browser over **WebSocket** (real time) or HTTP. It also serves the dashboard pages. Everything runs on a single port, **25555**.
3. **Dashboard in the browser.** Draws the instrument cluster in SVG and smoothly animates needles, numbers and warning lights.
4. **Buttons.** When you tap a button, the browser asks the server for the action (e.g. `hazard`). The server checks the safety rules and **simulates the configured key** on the PC, as if you had pressed it on the keyboard. The button lights follow the real game state: parking brake on, engine running, trailer coupled, hazards blinking, wiper speed.

### Button safety

To prevent anyone from pressing keys on your PC improperly, the server:

- only accepts the **actions listed** in `config/keys.json` (no other key can be sent);
- only accepts requests from the **local network** (127.x, 10.x, 172.16–31.x, 192.168.x);
- only presses the key if **ETS2 or ATS is in the foreground** (active window) on the PC.

---

## Installation and first run

1. [Download the latest Windows x64 ZIP](https://github.com/Nagrands/ets2-dashboard-web/releases/latest/download/ets2-dashboard-web-windows-x64.zip) and extract the `ets2-dashboard-web` folder anywhere on your PC (e.g. `C:\Games\ets2-dashboard-web`). Right-click the zip → **Extract All**. Don't run the program from inside the zip.
2. Open **`ets2-dashboard-web.exe`**. You don't need to install Java; it's bundled.
3. The wizard checks Steam folders, ETS2 and ATS plugins and the firewall rule. Use **Folder…** if necessary. Select the games and local subnet access (TCP port 25555 by default). Close the game before replacing a DLL. The wizard skips up-to-date plugins and requests administrator permission at most once per attempt. Review each result and select **Retry…** if needed. Reopen the wizard under **Plugins** at any time.
4. The program window shows the **dashboard address**, for example `http://192.168.0.10:25555/`. Under **Network**, select the adapter connected to the same network as your phone and click **Apply**. If you see `127.0.0.1`, the address only works on this PC. Connect the PC to the network and click **Refresh list**.
5. Click **QR code** on **Overview** and scan it with your phone camera or open the address in your browser. Choose a dashboard on your phone.
   - Tip: use "Add to Home Screen" to open the dashboard full screen, like an app.
6. Start the game. Once you're on the road, the dashboard lights up.

Use **•••** in the header to open the Server, Language and Help menus. The footer shows network status, port and version.

The Windows application has eight sections: **Overview** (game and telemetry status, dashboard URL, QR code and recent events), **Panels** (Modern, Classic and Custom dashboards with independent Windows favorites), **Maps** (ETS2 map progress, folder selection, rebuild and DLC report), **Network** (network adapter, refresh, dashboard and API addresses), **Controls** (edit, import, export and reset bindings), **Plugins** (setup and removal), **Logs** (search, filters and export), and **Settings** (theme, language, performance, startup and updates).

The Windows app includes Inter. Choose Dark or Light in Settings. Existing System preferences switch to Dark. Use the button to the right of Settings to collapse the sidebar to icons with tooltips. Click the button above the gear to expand it. The app includes Lucide icons. The app remembers your choice after restart. Cards stack in narrow windows. The minimum window size is 800 × 560.

In **Overview**, click the address to open the dashboard on the PC or use the copy icon beside it. **QR code** is available for a network address. With no sessions, the status reads **Waiting for a connection**. If you see **This PC only**, check the adapter under **Network**.

**Overview** estimates devices by unique IP address and counts each telemetry WebSocket as one session. At startup a background check validates dashboard configurations and checks for statically referenced files. See **Logs** for errors. The check does not execute JavaScript or cover dynamically generated paths.

In **Controls**, click a binding to edit it. Drag a command name or use the arrows to reorder commands, then click **Save**. **More** contains import, export, restore and reset.

Under **Panels**, search by name, ID or brand, open a dashboard on the PC, copy its direct link or scan its QR code. Click a preview to enlarge it. Links update when you apply your network changes.

Under **Network**, click **Check** to request the panel list from the selected address on this PC and look for the Windows firewall rule for the server port. This does not change firewall settings. Check access from your phone separately.

Under **Plugins**, the ETS2 and ATS cards compare each installed DLL with the bundled file. Close the game, click **Choose folder…**, select the game directory containing `base.scs` and confirm installation. **Remove…** renames that game's DLL to `.bak`, replacing any previous backup, and skips automatic installation for that game. Choose its folder again to reinstall. The shared wizard and the option to remove both plugins and the firewall rule remain available separately.

**Logs** shows the last 300 session events, newest first. Click **Time** to reverse the order. Scroll away from the newest events to pause automatic scrolling and return to that edge to resume it. Search for text, an IP address or a command to update the level counts. **Copy** (Ctrl+C in the table) copies selected rows (Ctrl or Shift), or all matches if nothing is selected. Filtering retains only visible selections. **Export** saves all matches in display order as UTF-8 text. **Clear all** shows total and hidden counts and, after confirmation, clears the session history including recent events on **Overview**. The server file `ets2-dashboard-web.log` is kept.

The first time each Windows user runs an EXE with this feature, including after an upgrade, the app offers to create a desktop shortcut. Declining or closing the prompt dismisses it permanently for that profile.

Choose **Settings → Application → Create shortcut** to add or restore the shortcut. After moving the app, run the EXE from its new folder and click the same button to update the existing shortcut without creating a duplicate. Unrelated shortcuts with the same name are left unchanged.

In **Settings**, both automatic options are off by default. In the packaged EXE, enable **Launch when I sign in to Windows** for the current user. After moving the app, run the new copy and enable startup again. Turn it off before deleting the application.

New installations check GitHub for stable releases in the background at startup. Clear **Check for updates at startup** in Settings to opt out. Upgrading preserves your preference.

Each new stable version triggers one notification. You’ll see a banner in the app or a Windows notification if the app is minimized to the tray. There’s no notification when you’re offline or up to date. **Check now** shows the result in Settings and Logs even when automatic checks are off. Select **Open release** to visit GitHub. Download and install updates manually.

Closing the window stops the server. Minimizing sends the program to the **Windows system tray** (next to the clock); double-click the icon to reopen it.

The first time the game loads the plugin, ETS2/ATS shows a notice about the telemetry SDK. That's normal: just confirm it.

---

## Mapping the buttons to your in-game keys

The dashboard buttons work by **simulating keyboard keys**. That's why the key configured in `config/keys.json` must be **the same** one set in your game controls.

### Default keys

The default ETS2/ATS keys come preconfigured:

| Dashboard button | Action (`keys.json`) | Default key | Scancode |
|---|---|---|---|
| Parking brake | `parkbrake` | Space | `0x39` |
| Hazard lights | `hazard` | F | `0x21` |
| Wiper + (on / faster) | `wiperup` | P | `0x19` |
| Wiper − (slower / off) | `wiperdown` | C | `0x2E` |
| Trailer (couple / uncouple) | `trailer` | T | `0x14` |
| Start/Stop (quick tap) | `startstop` | Q | `0x10` |
| Engine (tap in Premium Digital, hold on a combined button) | `engine` | E | `0x12` |
| OK | `ok` | Enter | `0x1C` |

If you've never changed these controls in the game, there's nothing to configure.

### Assign keys in the Windows app

Key bindings are saved in the background. Wait for confirmation before editing another binding or closing the window.

In **Controls**, click **+ Add** or an existing binding. Choose a name, built-in icon and physical US keyboard key. You can combine it with Ctrl, Shift and Alt. Use the list for Tab, Esc and individual modifiers. Duplicate shortcuts show ⚠. Use the arrows to reorder entries and × to delete one. **OK** updates the draft. **Save** writes `config/keys.json` and updates connected dashboards. Game settings stay unchanged.

Choose Press, Hold, Timer (milliseconds) or Toggle. Tap again on any dashboard to cancel a timer or turn off a toggle. Conflicting presses are rejected. The server releases keys when the game loses focus under default settings or the last working panel disconnects. Detection takes up to 2.5 seconds after the last heartbeat.

Swipe or use the dots to change button pages. An empty list hides controls. Premium Digital preserves its local layout. If you deleted the controls page, add buttons from the widget library.

**Export** saves the draft to a separate JSON file. Import can replace the list, add missing commands or update matches and add new ones. Restore selected defaults or all missing defaults. **Reset** replaces the draft with eight factory commands after confirmation. **Revert** restores saved bindings.

### Edit the file manually

1. **Check the key in the game.** In ETS2/ATS, open **Options → Controls** and note the key for each function, such as *Parking brake*, *Hazard warning*, *Wipers*, *Attach/Detach trailer*, *Engine start/stop* and *Activate*.
2. **Find the key's scancode** in the [table below](#scancode-table).
3. **Edit `config/keys.json`** (in the program folder) with Notepad. Change the action's `scancode`. The `tecla` field is just a name for you to read and shows up in the window log. For example, if your hazard lights are on **H**:

   ```json
   "hazard": { "scancode": "0x23", "tecla": "H", "descricao": "Hazards" },
   ```

4. **Save and restart** `ets2-dashboard-web.exe`.
5. **Test:** start the game, keep it in the foreground and tap the button. The program window logs every button received, for example `21:09:00  192.168.0.15  hazard [H]  ok`.

File rules:

- Don't change the **action names** (`parkbrake`, `hazard`…): the skins use them.
- An action removed from the file stops working and its button shows an error.
- The `scancode` can be written in hexadecimal (`"0x23"`) or decimal (`"35"`).
- If the file has a typo, the program logs the problem and falls back to the default keys.

### Why the scancode and not the letter?

The game reads the key's **physical position** (scancode), not the letter printed on it. That's why the table uses the positions of the standard US keyboard.

On a **Brazilian ABNT2 keyboard** almost every key matches the standard layout, with a few differences:

| On ABNT2 | Scancode |
|---|---|
| Ç | `0x27` |
| ~ (next to Ç) | `0x28` |
| ´ (acute accent) | `0x1A` |
| [ | `0x1B` |
| ] | `0x2B` |
| ' (quote, left of 1) | `0x29` |
| ; (next to the period) | `0x35` |
| / ? (next to right Shift) | `0x73` |

### Scancode table

| Key | Code | Key | Code | Key | Code | Key | Code |
|---|---|---|---|---|---|---|---|
| Esc | `0x01` | Q | `0x10` | A | `0x1E` | Z | `0x2C` |
| 1 | `0x02` | W | `0x11` | S | `0x1F` | X | `0x2D` |
| 2 | `0x03` | E | `0x12` | D | `0x20` | C | `0x2E` |
| 3 | `0x04` | R | `0x13` | F | `0x21` | V | `0x2F` |
| 4 | `0x05` | T | `0x14` | G | `0x22` | B | `0x30` |
| 5 | `0x06` | Y | `0x15` | H | `0x23` | N | `0x31` |
| 6 | `0x07` | U | `0x16` | J | `0x24` | M | `0x32` |
| 7 | `0x08` | I | `0x17` | K | `0x25` | , | `0x33` |
| 8 | `0x09` | O | `0x18` | L | `0x26` | . | `0x34` |
| 9 | `0x0A` | P | `0x19` | Enter | `0x1C` | Space | `0x39` |
| 0 | `0x0B` | Tab | `0x0F` | Backspace | `0x0E` | Caps Lock | `0x3A` |
| - | `0x0C` | Left Shift | `0x2A` | Left Ctrl | `0x1D` | Left Alt | `0x38` |
| = | `0x0D` | Right Shift | `0x36` | | | | |

| Key | Code | Key | Code | Numpad | Code | Numpad | Code |
|---|---|---|---|---|---|---|---|
| F1 | `0x3B` | F7 | `0x41` | Num 0 | `0x52` | Num 6 | `0x4D` |
| F2 | `0x3C` | F8 | `0x42` | Num 1 | `0x4F` | Num 7 | `0x47` |
| F3 | `0x3D` | F9 | `0x43` | Num 2 | `0x50` | Num 8 | `0x48` |
| F4 | `0x3E` | F10 | `0x44` | Num 3 | `0x51` | Num 9 | `0x49` |
| F5 | `0x3F` | F11 | `0x57` | Num 4 | `0x4B` | Num . | `0x53` |
| F6 | `0x40` | F12 | `0x58` | Num 5 | `0x4C` | Num + / − / * | `0x4E` / `0x4A` / `0x37` |

### Limitations

- **Shortcuts** support Ctrl, Shift and Alt with one main key.
- **"Extended" keys don't work:** arrows, Insert, Delete, Home, End, Page Up/Down, **right** Ctrl and Alt, numpad Enter and `/`. Use another key for those functions in the game.
- The dashboard has 3 wiper speeds; the game only reports on/off, so the dashboard counts the taps. If you change the wipers from the keyboard, the dashboard resyncs right after.

---

## Tray menu and networking

Right-click the tray icon to see the server status and address, open the dashboard, copy the link, restart the server, open network settings, logs or preferences, or exit. Double-click to restore the window. Use the arrow keys, Enter and Esc to navigate.

In **Network**, **All interfaces** accepts connections on every interface. The adapter determines the link and QR code. To restrict the listener, select **Specific IPv4** and choose or type a local IPv4 address assigned to the PC. Select `127.0.0.1` for access from this PC only.

Enter a TCP port from 1 to 65535 and click **Apply**. The web server restarts and active connections close. Open the new link on your phone. Browsers store separate preferences for each address and port. **Allow LAN access** requests administrator approval for a Windows firewall rule on the current port. Existing rules remain unchanged.

On failure, the app tries to restore the previous settings. If the server is stopped, check the IP and suggested port and click **Apply**. Startup uses `--porta=` first, then the saved TCP port, then `Port` in `app.properties` (usually 25555).

## Other settings

Under **Settings → Telemetry rate** select Economy (20 Hz), Balanced (30 Hz, default) or Maximum (60 Hz). The server shares a snapshot across dashboards and applies changes without a restart. If a preference cannot be saved, Windows restores its previous value and displays a warning.

In the dashboard toolbar, **Auto** follows the server limit. Choose 20, 30 or 60 Hz to set a lower limit for this browser, address and port. The lower limit wins. The browser keeps its preference when the server rate changes. HTTP fallback waits 50 ms after each successful response. Rendering runs separately at up to 60 frames per second. The browser smooths gauge movement and displays new gears, switch positions and speed limits immediately. Each WebSocket has its own pending write so that a slow connection does not hold up the others.

File `config/app.properties` (restart the program after changing it). The file has no comments: this table is the reference for each key.

| Key | Default | Purpose |
|---|---|---|
| `Port` | `25555` | Port for the dashboard, the API and the buttons. |
| `UseTestTelemetry` | `false` | `true` uses the fixed data in `Ets2TestTelemetry.json` instead of the game (useful for testing skins). |
| `KeysLanOnly` | `true` | Only accepts buttons coming from the local network. |
| `KeysAnyWindow` | `false` | `true` sends keys to **any** active window. Use for testing only. |
| `KeyPressMs` | `80` | How long the key is held down (ms). Increase it if the game "misses" taps, e.g. at low FPS. |
| `KeyReleaseMs` | `40` | Pause after releasing the key (ms). |
| `BroadcastUrl` | empty | URL that periodically receives the telemetry via POST (optional). |
| `BroadcastRate` | `10` | Broadcast interval, in seconds (1 to 86400). |
| `BroadcastUserId` / `BroadcastUserPassword` | | Sent in the `X-UserId` / `X-UserPassword` headers (Base64). |

There's also `config/settings.json`, created by the program itself with the game folders and the chosen network. You don't need to edit it.

Invalid fields fall back to their defaults while valid fields are retained. If the JSON cannot be parsed, the app uses defaults. Before overwriting a damaged file for the first time, it creates a private backup named `settings.json.*.bak` in `config`. Keep this backup private because it may contain local paths.

---

## Command-line options

| Option | Effect |
|---|---|
| `-uninstall` | Removes the plugin from the games and the firewall rule. |
| `--sem-janela` | Runs in the console only (no window, no tray icon, no setup wizard). |
| `--porta=25560` | Uses another port for this run. |
| `--dados-teste` | Uses `Ets2TestTelemetry.json` instead of the game for this run. |
| `--qualquer-janela` | Sends keys to any active window (**testing only**). |

Example: `ets2-dashboard-web.exe --sem-janela --dados-teste`

---

## Troubleshooting

| Symptom | What to do |
|---|---|
| The phone can't open the address | Check that both are on the same Wi-Fi network and that you picked the right network in the window. If you use a third-party antivirus/firewall, allow TCP port 25555. |
| "Game not running" in the window | Start ETS2/ATS. |
| "Waiting for the telemetry plugin" | The plugin wasn't loaded: use **Server → Setup wizard** and restart the game. |
| A button says the game isn't in the foreground | Click the game window on the PC to make it active. |
| A button does nothing in the game, but the log says `ok` | The key in `keys.json` doesn't match the game controls; see [Mapping the buttons](#mapping-the-buttons-to-your-in-game-keys). If it does, increase `KeyPressMs`. |
| "Could not open port 25555" | Another program (or another copy of this one) is using the port. Close it or use a different `Port` / `--porta=`. |

The full log is in `ets2-dashboard-web.log`, in the program folder.

---

## API

For anyone who wants to create skins or integrate other programs:

| Route | Description |
|---|---|
| `GET /` | Skin menu. |
| `GET /config.json` | List of installed skins. |
| `GET` or `POST /api/ets2/telemetry` | JSON with all telemetry (`game`, `truck`, `trailer1`…`trailer10`, `job`, `cargo`, `navigation` and events). Full example in `Ets2TestTelemetry.json`. |
| `WS /api/ws` | WebSocket: send the text `r` and receive the JSON. Send `r` again after each response to keep the stream going. |
| `GET /api/keys/ping` | `{"ok":true,"jogoEmFoco":true}` (`jogoEmFoco` = game in focus) |
| `GET /api/keys/{action}` | Presses the action's key. Responses: `200` ok · `403` outside the local network · `404` unknown action · `409` game not in the foreground. |

---

## Building from source

Requirements: **Windows 10/11 64-bit** and **JDK 21** (recommended: Eclipse Temurin). Building the embedded RouteProbe also requires Git, Node.js 22 with npm and internet access. Maven is downloaded automatically by the wrapper (`mvnw.cmd`).

```
build.bat
```

Produces `dist\ets2-dashboard-web\` with `ets2-dashboard-web.exe`, the bundled Java (only the modules in use), `html\`, `config\` and `plugins\`. That folder can be copied to another PC. Finally, the same content is zipped into `download\ets2-dashboard-web-windows-x64.zip`. GitHub Actions verifies the ZIP before uploading the application as a build artifact.

- Build and run the tests only: `mvnw.cmd test`
- On macOS with JDK 21 or later, double-click [mac-preview.command](mac-preview.command) in Finder to start the desktop UI with test telemetry. Open it again to stop. From the project root, run `./mac-preview.command start`, `./mac-preview.command status` or `./mac-preview.command stop`. The script builds the JAR when needed, resets preview settings in `target/mac-preview` on each launch and starts the server at http://127.0.0.1:25555/.
- Run without packaging: `mvnw.cmd package`, then `java -jar target\ets2-dashboard-web.jar` (from the project folder)

### Code structure

```
src/main/java/ets2painelweb/
  App.java          entry point and command-line options
  runtime/          ApplicationRuntime starts and stops services
  catalog/          PanelCatalog and PanelDefinition for Windows and the browser
  config/           AppConfig, PersistedSettings and atomic writes through SettingsStore
  telemetry/        GameSharedMemoryReader (JNA), TelemetryStructLayout, TelemetryJsonMapper, TelemetryJsonSource, TelemetrySampler
  keys/             KeyActionWhitelist, GameKeyPressService, LocalNetworkAddresses, WindowsScancodeKeySender (SendInput)
  web/              WebServer: HTTP and WebSocket (Javalin)
  setup/            FirstRunSetup, PluginInstaller, SteamLibraryLocator, LocalSubnetFirewallRule (UAC)
  broadcast/        TelemetryBroadcaster: optional periodic telemetry upload
  ui/               MainWindow (Swing) and tray icon
src/main/resources/
  telemetry-layout.json   position of each field in the plugin's memory
html/               menu, dashboard core and skins (JavaScript/SVG)
config/             app.properties and keys.json
plugins/            the game's telemetry plugin (DLL)
tools/layout-gen/   generates telemetry-layout.json from the plugin's struct definition
tools/icon-gen/     generates the icon (app.ico, app-icon.png and tray-icon.png): java tools\icon-gen\IconGen.java
packaging/          executable icon (app-icon.svg is the reference drawing)
```

The modern panels share `html/skins/modern/`. Run `npm ci --prefix tools/web-test`, `npm --prefix tools/web-test run browser` and `node tools/web-test/panels.cjs` to test both languages using simulated telemetry and controls.

### Shared memory

The plugin publishes a 21,520-byte structure at `Local\SimTelemetrySCS`. The `telemetry-layout.json` file describes the position and type of each field. It's generated by `tools/layout-gen/gerar.bat` with the C# compiler that ships with Windows, from the plugin's struct definition, so reading matches the plugin's writing byte for byte.

---

## Creating a skin

1. Copy the `html/skins/template` folder to `html/skins/<skin-name>` (lowercase letters, digits and `-` only).
2. In `config.json`, change `name` (same as the folder name), `title` and `author`. Set `category` to `custom` and optionally set `brand`. Unbranded custom skins appear under **No brand**. Replace or remove the template's `titles`, `credits` and `descriptions` (keys `ru` and `en`). Missing categories default to Custom. Keep `type` set to `classic` for the template. The `modern` type loads shared modern assets. Optional `order` controls sorting. Set `autoBind` to false only if the skin updates all fields itself. Refresh the browser menu and restart the desktop app to refresh its list. Leave `width` and `height` at `-1`: the size is responsive and the kit fits the dashboard and the button bar to any screen.
3. Don't touch `dashboard.html`: it only holds the four slots the kit uses (`#cl-cluster`, `#cl-root`, `#cl-status` and `#cl-controls`).
4. In `dashboard.js`, `build(k)` returns the dashboard SVG and `render(k, data)` updates the values every frame.
5. Background and button bar colors: CSS variables in `dashboard.css` (the full list, with default values, is in `html/scripts/cluster-kit.css`).
6. For the menu thumbnail, save a screenshot of the dashboard as `dashboard.jpg` (Russian) and `dashboard.en.jpg` (English).
7. To test without the game: `ets2-dashboard-web.exe --dados-teste`, and edit `Ets2TestTelemetry.json` as you like (it's reread on every request).

### Registering the skin

```js
Cluster.create({
    width: 1920,          // drawing size (SVG viewBox)
    height: 720,
    forceMph: false,      // true = always miles; false = km/h in ETS2 and mph in ATS
    build: build,
    render: render,
    filter: function (k, data) { },        // optional: adjusts data before interpolation
    init: function (k, skinConfig) { },    // optional: runs once after the screen is set up
    keys: { labels: { parkbrake: 'PARK BRAKE' } }   // optional; keys: false removes the button bar
});
```

A variant that only changes options reuses another skin: `Cluster.useBaseSkinWithOverrides('default', { forceMph: true })` (see `default-mph`).

### The `k` context (passed to `build` and `render`)

| Member | Purpose |
|---|---|
| `k.mph`, `k.kmToCurrentUnit` | `true` when the unit is miles; factor to convert km into the current unit. |
| `k.u.speed`, `k.u.dist`, `k.u.temp`, `k.u.vol`, `k.u.cons`, `k.u.press` | Current unit labels. |
| `k.el.<name>` | SVG element whose id is `c-<name>`. |
| `k.on` | Electrics on. When off, the kit adds the `cl-off` class to the SVG: elements with class `lit` dim, `lcd` ones disappear and warning lights turn off. |

**Drawing** (they return SVG text to join in `build`; angles in degrees, 0 = up, clockwise):

| Function | Draws |
|---|---|
| `k.text(x, y, text, { id, size, fill, anchor, weight, family, ls, cls })` | Text. |
| `k.dial({ id, cx, cy, r, min, max, a0, a1, major, minor, label, labelSize, zones, needle })` | Gauge with ticks, numbers and needle. `zones: [{ from, to, color }]`, `needle: { color, len, tail, w, hub }`. |
| `k.needle(id, cx, cy, a0, { color, len, tail, w, tip, hub })` | Needle only. |
| `k.arcBar({ id, cx, cy, r, a0, a1, w, color, bg })` | Arc bar. |
| `k.bar({ id, x, y, w, h, color, bg, rx, vertical })` | Straight bar. |
| `k.icon(name, x, y, color, id, scale)` | Icon (list in `Cluster.icons`). |
| `k.warningLight(name, x, y, color, id, scale, 'dim')` | Warning light: invisible when off; with `'dim'` it stays faintly visible. |
| `k.polarFromTopClockwise(cx, cy, r, degrees)`, `k.arcPath(cx, cy, r, a0, a1)` | Geometry. |

**Updating** (in `render`; they only touch the DOM when the value changes):

- `k.setDial(id, value)`, `k.setArc(id, 0..1)`, `k.setBar(id, 0..1)`
- `k.setText(name, text)`, `k.setAttr(name, attribute, value)`, `k.toggle(name, on)`
- `k.fillStandardTextsAndWarningLights(data)` fills in every standard id present in the drawing:
  - texts: `speedVal gearText gearMode gearNum odo tripVal clock weekday rest eta jobLeft deadline dist cruise temp oilTemp fuelPct fuelAmount avg range adbluePct limit/limitVal airVal voltVal oilPress jobFrom jobTo cargoName income truckName`;
  - warning lights: `blinkL blinkR hazard park low high beacon pbrake air oil water batt fuelWarn adblueWarn ret mbrake cruiseOn wipersOn trailerOn engineOn`.

**Ready-made values:** `k.speed(t)`, `k.gearDisplay(t)`, `k.fuelFrac(t)`, `k.adblueFrac(t)`, `k.fuelRangeOrNull(t)`, `k.averageConsumptionText(t)`, `k.temp(c)`, `k.vol(l)`, `k.press(psi)`, `k.routeDistanceText(meters)`. `data.derived` provides `clock`, `weekday`, `rest`, `eta`, `jobLeft`, `deadline`, `routeProgress` and `trip`.

The T1 trip odometer resets when you tap an element with the `cl-trip-reset` class. Numbers arrive already interpolated by the core, so needles move smoothly.

---

## License and credits

Based on [ETS2 Painel Web by igor-r-lobo](https://github.com/igor-r-lobo/ets2-painel-web). Changes on 2026-12-12 include Russian and English localization, a new menu, three modern dashboards and automated Windows packaging. The original skin credits are retained in each configuration.

Distributed under the **GPL-3.0** license (see `LICENSE`).

The telemetry plugin (`plugins/ets2-telemetry-server.dll`) and the memory structure definition in `tools/layout-gen/` come from the [ETS2 Telemetry Server](https://github.com/Funbit/ets2-telemetry-server) project (GPL-3.0). Euro Truck Simulator 2 and American Truck Simulator are trademarks of SCS Software; this project is not affiliated with SCS.

### Route Advisor map diagnostics

The [standalone Windows x64 probe](tools/route-probe/README.md) checks the ETS2 base map without DLC. Version 3 reads lane directions and tests an intercity route separately from the dashboard. Navigation is still in development.

### Route Advisor • experimental ETS2 panel

In the ••• menu, the ←, △ and → buttons send `turnleft` (key `[`), `hazard` (`F`) and `turnright` (`]`). If an older keys.json lacks a command, its button is disabled. Restore missing default commands in Controls and save the changes. Only active signals appear above the speed. Arrows flash in sync with the truck lamps and stay steady with reduced motion enabled. When only simultaneous lamp flashes indicate hazards, the indicators disappear 1.2 seconds after the last joint flash.

RouteProbe reads available city and company names and translations from text definitions in the game archives. The dashboard uses its selected language and falls back to job or definition names, then formatted IDs for older maps. Rebuild the map under Maps to pick up translations.


Extract to a writable folder, launch `ets2-dashboard-web.exe` and open Route Advisor. The bundled offline RouteProbe locates ETS2 via the saved game path or Steam and builds `maps/ets2/network.local.json` in the background. The panel loads it automatically. No separate Node.js installation is needed.

Open **Maps** in the desktop app to view the ETS2 folder, preparation status, loaded DLC and errors from the latest build. **Choose folder…** sets a separate game path for Route Advisor without changing plugin settings. **Detect automatically** restores detection using the game settings and Steam libraries. If a manually selected folder becomes unavailable, choose another or restore automatic detection.

**Rebuild map** requests a fresh build even if the files have not changed. **Map folder** opens the map directory or the application folder if it does not exist yet. **Open report** opens the latest available report. The browser shows the current step during initial preparation. The percentage and sector counts refer to sector reading only. The map opens automatically when ready.

At startup the server checks archive sizes and modification times, generator version and map checksum. It then checks the files every five seconds. Before building, it waits for the Steam download folder for ETS2 to clear and for 30 seconds without changes. If the files change during generation, the server discards the result and tries again.

On a recognized roundabout, the route follows the curve. The navigator announces the exit before you enter and prompts you again as you approach it. If the exit order is uncertain, both prompts omit the number. If you miss the exit and need another lap, you will hear “Continue around the roundabout”. Recalculation favors continuing ahead and respects travel directions.

Route detail depends on game map data. Older maps still open. Regenerate manually imported files with RouteProbe to add junction geometry. The built-in generator updates its map automatically.

The previous map stays available during an update. Open panels automatically load the new map when the shared trip ends. Reach the final stop for a manual route, deliver or cancel the job for an order, or clear the route manually. Disconnects and intermediate stops do not end a trip.

An existing `network.local.json` next to the EXE remains a fallback. On failure check the game path, folder permissions and `maps/ets2/report.json` if available. The server retries a failed build after two minutes.

A matching job uses the city and company IDs. If no exact match is available, search by city token such as `berlin` or tap the road. Choose a destination or add a stop. Tap the summary to remove a stop. The crosshair follows the truck.

At startup the bundled RouteProbe reads known DLC archives from the ETS2 directory. Border roads and junctions can require two regions. Unknown restrictions exclude a segment from routing. Availability is inferred from files. The active game profile is not checked. DLC support has been tested with synthetic data only.

In `maps/ets2/report.json`, `dlc.loaded` lists included archives and `dlc.failed` lists errors. If a DLC is damaged, the first build uses the available network. Any existing working map is retained and may show outdated roads. Verify game files in Steam. The server retries automatically.

Server-loaded maps share stops until the server restarts. Use a trusted LAN since connected clients can read the map and change the route. Opening a local file instead enables independent viewing. Without the game, choose a starting point manually. RouteAdvisor.html works without the server or telemetry.

Check positioning, rotation, interchanges and rerouting in ETS2. Speeds are estimates, ferries are excluded and some depots are disconnected. Perspective is schematic. The embedded generator targets ETS2 sector version 907. Mods are unsupported.

Near the route, the marker follows the route line using elevation and heading. At interchanges, the navigator considers recent movement and nearby roads. A sustained deviation restores the reported position and triggers rerouting.

The panel shows the next two manoeuvres. Turn distances use physical game-world metres. Remaining kilometres and ETA on the ETS2 clock include all stops. RouteProbe 3 lacks scale boundaries, so distances and travel times use a factor of 3 within 800 m of depots and 19 elsewhere. Estimates may differ from the game GPS, especially in cities and the UK. (+1) means tomorrow. Without a game clock, the panel shows travel duration.

The warning distance adjusts to your speed. Each prompt stage plays once per manoeuvre. In a narrow Windows dashboard catalog, previews move above the description and buttons wrap onto another line.

Tap the speaker, select **This device** and tap **Test voice**. Your browser needs an offline voice in the dashboard language. Voice, volume and prompt frequency are saved per browser. For backup, open Route Advisor on the gaming PC, select **Backup on disconnect**, test the sound and leave the tab open. On the shared map, the backup tab takes over upcoming prompts a few seconds after disconnection. Manually loaded maps operate independently.
