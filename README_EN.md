<div align="center">

# PluEssentials

**All-in-one Minecraft 26.1 server plugin**
Player features · Admin tools · Economy · Player market · Land claims · Recharge · Menus / NPC / Signs · Bilingual (Chinese / English) · Embedded Web Admin Panel

![Minecraft](https://img.shields.io/badge/Minecraft-26.1%20%7C%201.21.3%2B-62B47A?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)
![Version](https://img.shields.io/badge/version-3.3.6-blue?style=flat-square)
![API](https://img.shields.io/badge/api--version-1.21-lightgrey?style=flat-square)
![Economy](https://img.shields.io/badge/economy-built--in-2ea44f?style=flat-square)
![Groups](https://img.shields.io/badge/groups-built--in-2ea44f?style=flat-square)
![Recharge](https://img.shields.io/badge/recharge-WeChat%20JSAPI-07C160?style=flat-square)
![Nickname](https://img.shields.io/badge/nickname-Chinese-ff69b4?style=flat-square)
![Deps](https://img.shields.io/badge/dependencies-none-brightgreen?style=flat-square)
![Build](https://img.shields.io/badge/build-Maven%20%7C%20Vite-success?style=flat-square)
![License](https://img.shields.io/badge/license-MIT-blue?style=flat-square)

[Features](#features) · [Install](#quick-start) · [Configuration](#configuration) · [Economy](#economy-system) · [Groups](#permission-groups) · [Recharge](#recharge-system) · [Nicknames](#chinese-nicknames--chinese-ids) · [Commands](#commands) · [Web Panel](#web-admin-panel) · [API](#rest-api) · [Build](#building-from-source)

**Author / Developer / Maintainer: [stonestsy](https://github.com/stonestsy)**

**Documentation language: [简体中文](README.md) | English**

</div>

---

## Introduction

PluEssentials packs the features most servers need into a **single jar**: essential player commands, admin tools, security controls, economy and trading, land claims, login system, announcements and rules, plus an **embedded Web Admin Panel** (built on the JDK's `HttpServer` — no Nginx or Spring needed).

3.3.3 fixes permission-group defects: Web API JSON field parsing now restores `\uXXXX` and escaped quotes (colored prefixes and non-ASCII text are no longer stored as literals); YAML group saving writes a complete snapshot, so periodic `flush` can no longer read a half-rebuilt file; a failed storage read keeps the in-memory groups instead of clearing online permissions; `none` / `-` are rejected as reserved group names; the web group update validates the parent before writing prefix / weight; adding a member by UUID requires a real player.

3.3.2 completes the built-in permission groups: adds **parent/child inheritance** with cycle detection and resolves permissions by "weight then inheritance depth" (higher weight overrides lower, child overrides parent, and a `-` negated node can be overridden); adds `/group members` and `/group parent` sub-commands plus full tab completion; permission / inheritance changes and `/plureload` now reapply instantly to online players; adds an optional chat group prefix (`chat.format`); the Web panel gains parent editing, member view / removal and permission search; older databases automatically get the `parent` column added to `plu_groups` on startup.

3.3.1 expands storage backends: supports **YAML / MySQL / PostgreSQL / SQLite / MongoDB / Redis**, adds a colored startup banner on plugin load, and fixes `/plureload` database reconnection and SQLite type conversion issues.

3.3.0 adds **Chinese / English bilingual support**: set `language: en` in `config.yml` and in-game messages, command help, menus, shortcuts, GUIs, signs, kick / ban messages, the Web Admin Panel (including Element Plus components) and the `/pay` recharge page all switch to English. Run `/plureload` to switch instantly without restarting.

3.2.0 improves custom menus: menu items can write / give items with **NBT tags**, menus can bind to a **short command** (e.g. `/shop`) or an **item with specific NBT tags** (right-click to open); adds **global custom shortcuts** (`shortcuts.yml`, e.g. `/m` / `/s` mapping to multiple player / console commands with aliases, permissions and cooldowns); and extends [placeholder variables](#placeholder-variables) (location, health, balance, group, time, etc. shared by menus / shortcuts / NPC / signs / TAB). All of it can be edited from the Web panel.

Since 3.1.0, **Minecraft 26.1** is supported: compiled against `spigot-api 26.1.2` while `plugin.yml` keeps `api-version: 1.21`, so the same jar runs on both **26.1.x** and **1.21.3+** (tested on Paper 26.1.2 and Paper 1.21.3). Because it uses `Attribute.MAX_HEALTH` (introduced in 1.21.3), **use 3.0.0 for 1.21.2 and older**.

3.0.0 added: **WeChat Pay JSAPI recharge** (use `wechatpay.mock: true` for mock payments during testing; production requires merchant credentials), **Chinese nicknames & Chinese ID compatibility**, **custom menus**, **NPCs (built-in + Citizens)**, and **command signs**, with full command usage and permission nodes documented.

No heavyweight frameworks are used. The Web frontend is a Vue 3 build packed into the jar; the storage layer supports **YAML** plus **MySQL / PostgreSQL / SQLite / MongoDB / Redis**, switchable via config.

**Economy and permission groups are built in**: balances, transfers, balance leaderboard, player market (GUI trading), redeem codes, and admin balance adjustments form a complete loop; permission groups support groups, parent/child inheritance, prefixes, weights, and permission nodes, automatically injected into Bukkit's permission system on login. **No Vault, economy plugin, or LuckPerms required** — see [Economy System](#economy-system) and [Permission Groups](#permission-groups).

| Item | Description |
|------|-------------|
| Version | 3.3.6 |
| Server | Bukkit / Spigot / Paper **26.1.x**, compatible with **1.21.3+** |
| Java | 21+ (MC 26.1 servers require Java 25) |
| Artifact | `PluEssentials-3.3.6.jar` (~23 MB, bundles MySQL / PostgreSQL / SQLite / MongoDB drivers and frontend assets) |
| External dependencies | **None** (economy, groups, Web panel, recharge, NPCs all built in; Citizens optional) |

---

## Features

### Player Features

| Module | Commands | Description |
|--------|----------|-------------|
| Homes | `/home` `/sethome` `/delhome` `/homes` | Multiple homes, limits per permission group |
| Teleport requests | `/tpa` `/tpaccept` `/tpdeny` | With timeout, auto-cleaned when target goes offline |
| Death return | `/back` | Return to last death location |
| Kits | `/kit` | Supports cooldowns |
| Spawn | `/spawn` | Set by admins with `/setspawn` |
| Warps | `/warp` | Managed by admins with `/setwarp` `/delwarp` |
| Economy | `/money` `/pay` `/baltop` | Balance, transfers, balance leaderboard |
| Player market | `/market` | GUI shop: list / buy / remove |
| Land claims | `/claim` | Claim land with block & container protection |
| Announcements | `/news` | Shown as a **written book** |
| Rules | `/rules` | Shown as a **written book** |
| Login | `/register` `/login` | Unauthenticated players cannot move, interact, or chat |
| Redeem codes | `/redeem` | Redeem codes for currency; usage limits, expiry, one use per player |
| Chinese nicknames | `/nick` | Chinese display name (chat / TAB) without changing the real login name |
| Recharge | `/charge` | Get a recharge bind code and the WeChat JSAPI recharge page |
| Custom menus | `/menu` | GUI menus: run commands / give NBT items / submenus; bind short commands & NBT items |
| Shortcuts | `/shortcut` | Global custom short commands (e.g. `/m`) running multiple player / console commands with aliases, permissions, cooldowns |

### Admin Features

| Module | Commands |
|--------|----------|
| Player state | `/fly` `/gamemode` `/heal` `/feed` `/god` `/vanish` `/speed` `/clear` |
| Inventory viewing | `/invsee` (editable, with session lock), `/enderchest` |
| Bans (UUID) | `/ban` `/tempban` `/unban` `/banlist` |
| Bans (IP) | `/ipban` `/ipunban` `/ipbanlist`, enforced at login |
| Whitelist | `/whitelist on\|off\|add\|remove\|list` (alias `/wl`) |
| Audit & stats | `/chatlog` (chat history), `/seen` (first login / playtime) |
| Forced actions | `/sudo` `/healall` `/feedall` |
| Permission groups | `/group` (groups, parent/child inheritance, prefix, weight, permission nodes; replaces LuckPerms) |
| NPCs | `/npc` (built-in entities / Citizens player-skin NPCs; run commands or open menus) |
| Command signs | `/cmdsign` (right-click a sign to run a command; optional permission node) |
| Messaging & maintenance | `/broadcast` `/plureload` `/setwarp` `/delwarp` |

### Web Admin Panel

Open `http://<server-ip>:8080/` in a browser:

- **Dashboard** — TPS, memory, online players, uptime, built-in economy & groups status, total server money
- **Players** — kick / heal / feed / kill / god / fly / clear inventory / gamemode / private message / teleport / view inventory / ban
- **Console** — live log + run any command
- **Plugins & Worlds** — enable / disable / reload plugins; time / weather / difficulty
- **Economy · Market · Groups · Claims · Redeem** — full graphical management
- **Recharge** — package CRUD, order list, manual delivery confirmation, mock payment status
- **Nicknames** — set / clear player nicknames from the web
- **Custom Menus** — visually edit title, rows, slots, material, lore, NBT tags, give-on-click, commands, submenus, short commands and bound items
- **Shortcuts** — manage global short commands: aliases, permission nodes, cooldown, command list
- **NPCs** — create, edit actions, delete, Citizens status indicator
- **Command Signs** — list, add, delete, permission nodes
- **Announcements & Rules** — edit on the web, rendered as books in-game
- **Accounts · Bans · IP Bans · Whitelist · Chat Log**
- **Warps · Scheduled Tasks (Cron) · Server Control** (stop / reload / broadcast)

---

## Quick Start

### 1. Requirements

- Server **Java 21+** (MC 26.1 servers require **Java 25**; Java 21 is enough for 1.21.x)
- Minecraft **26.1.x** (Bukkit / Spigot / Paper), compatible with **1.21.3+**; use 3.0.0 for 1.21.2 and older

### 2. Installation

```text
1. Download PluEssentials-3.3.6.jar
2. Put it into the server's plugins/ directory
3. Start the server; config and data files are generated under plugins/PluEssentials/
4. Done — economy, permission groups and the Web panel work out of the box, no dependencies needed
```

> Economy, groups, login, market and claims are all implemented by this plugin itself and do not depend on Vault / LuckPerms. If you already have them installed, you can keep them (no conflicts) or remove them.

### 3. Logging in to the Web Panel

Edit `plugins/PluEssentials/config.yml` to set a password, then restart (or run `/plureload`):

```yaml
web:
  enabled: true
  host: "0.0.0.0"
  port: 8080
  password: "change-me-to-a-strong-password"
```

Then open `http://<server-ip>:8080/` in a browser.

---

## Configuration

The configuration file is `plugins/PluEssentials/config.yml`:

```yaml
prefix: "&7[&bPluEssentials&7] "
language: zh               # zh = Chinese, en = English (in-game + Web panel + recharge page)

# ---------- Web Admin Panel ----------
web:
  enabled: true
  host: "0.0.0.0"          # Bind address
  port: 8080               # Listen port
  password: "admin123"     # Login password; change this in production
  token-expiry: 60         # Session lifetime (minutes)
  console-buffer: 500      # Number of console log lines kept in memory
  external-web-dir: ""     # External frontend directory; empty uses the embedded panel

# ---------- Data Storage ----------
database:
  enabled: false           # false = YAML files; true = use the selected database
  type: "mysql"            # mysql | postgresql | sqlite | mongodb | redis
  host: "localhost"        # MySQL / PostgreSQL / MongoDB / Redis host
  port: 0                  # 0 = default port for type (mysql 3306 / postgresql 5432 / mongodb 27017 / redis 6379)
  database: "pluessentials" # Database name for MySQL / PostgreSQL / MongoDB
  username: "root"
  password: ""
  sqlite-file: "pluessentials.db"   # SQLite file (relative to plugin data folder, or absolute path)
  redis-database: 0        # Redis database index
  uri: ""                  # Optional full connection URI/URL; overrides host/port/user/password/database
  table-prefix: "plu_"     # Table / collection / Redis key prefix; SQL tables are created automatically

# ---------- Spawn ----------
spawn:
  use-world-spawn: true    # Use the world spawn if no spawn is set

# ---------- Whitelist ----------
whitelist:
  enabled: false           # /whitelist on|off updates this value

# ---------- Homes ----------
home:
  default-limit: 5
  limits:                  # Permission plu.home.limit.<name> maps to a limit
    member: 20
    admin: 50

# ---------- Teleport Requests ----------
tpa:
  timeout: 60              # seconds

# ---------- Death Return ----------
back:
  enabled: true
  death-message: "&cYou died! Use &e/back &cto return to your death point."

# ---------- Kits ----------
kits:
  starter:
    cooldown: 0
    items:
      - {material: STONE_SWORD, amount: 1}
      - {material: STONE_PICKAXE, amount: 1}
      - {material: COOKED_BEEF, amount: 16}
  premium:
    cooldown: 3600
    items:
      - {material: DIAMOND_SWORD, amount: 1}
      - {material: GOLDEN_APPLE, amount: 8}

# ---------- Player Market ----------
market:
  tax-percent: 0           # Sales tax (percentage, 0 = tax-free)
  max-items-per-player: 10 # Max active listings per player

# ---------- Built-in Economy ----------
economy:
  enabled: true
  currency-name: "金币"     # Currency name shown in messages and on the web
  currency-symbol: ""      # Currency symbol, e.g. "$" shows $1,234.56
  decimals: 2              # Decimal places (0-4)
  starting-balance: 100    # Initial balance granted on first join (0 = disabled)

# ---------- Land Claims ----------
claims:
  max-per-player: 2        # Max claims per player
  max-radius: 16           # Max radius per claim (side length = 2*radius+1)

# ---------- Custom TAB ----------
tab:
  enabled: true
  header: "&b&lPluEssentials &7| &f在线 &a{online}&7/&a{max}"
  footer: "&7世界: &a{world} &7| 余额: &a{balance} &7| 时间: &a{time}"

# ---------- Login System ----------
login:
  enabled: true

# ---------- Chinese Nicknames ----------
nickname:
  enabled: true
  max-length: 16           # Character count; a Chinese character counts as 1

# ---------- Chinese ID Compatibility ----------
compat:
  # Vanilla clients still only allow ASCII names; when enabled the plugin will not reject non-ASCII names
  allow-non-ascii-names: true

# ---------- Custom Menus / Shortcuts / NPCs / Command Signs ----------
menus:
  enabled: true
shortcuts:
  enabled: true
npcs:
  enabled: true
  use-citizens: false      # Let Citizens handle all NPCs when installed (player type always tries Citizens)
cmdsigns:
  enabled: true
  write-label: true        # Rewrite the first three sign lines on creation

# ---------- Recharge (WeChat Pay APIv3 JSAPI Official Account Payment) ----------
wechatpay:
  enabled: false           # Master switch for recharge
  mock: true               # true = mock payment (no merchant credentials needed)
  app-id: ""               # Official Account AppID
  app-secret: ""           # Official Account AppSecret (OAuth -> openid)
  mch-id: ""               # Merchant ID
  cert-serial-no: ""       # Merchant API certificate serial number
  private-key-path: "apiclient_key.pem"  # Merchant private key (PKCS#8 PEM)
  api-v3-key: ""           # 32-character APIv3 key
  notify-url: ""           # https://your-domain/api/pay/notify
  public-base-url: ""      # https://your-domain; empty falls back to 127.0.0.1:port
  platform-cert-path: ""   # WeChat Pay platform certificate; enables callback signature verification
  description: "Minecraft 服务器充值"
recharge:
  min-fen: 1               # Minimum amount per order (fen)
  max-fen: 1000000         # Maximum amount per order (fen)
```

### Language (Chinese / English)

`language` in `config.yml` controls the plugin language; the default is `zh`:

```yaml
language: zh   # Chinese
# language: en # English
```

When set to `en`, the following switch to English:

- **In-game**: all command feedback, help text, errors, kick / ban / whitelist messages, default menus, menu GUI, player market GUI, command sign labels, TAB header/footer, default announcement / rule book content, etc.
- **Web Admin Panel**: all page text, sidebar menu, dialog prompts and Element Plus components (pagination, date picker, etc.)
- **Recharge page**: the entire `/pay` player recharge page
- **API errors**: `{"error":"..."}` messages returned by `/api/*`

Run `/plureload` after changing it (no server restart needed). Custom data such as `economy.currency-name`, menu titles and announcements is kept as written; content matching the plugin's built-in strings (e.g. `金币`, default menus) is displayed in English automatically.

### Announcements & Rules

`plugins/PluEssentials/announcements.yml` (generated on first start; also editable in the Web panel under "Announcements & Rules"):

```yaml
news:
  title: "&6服务器公告"
  author: "服务器管理组"
  pages:
    - "&6欢迎来到服务器！"
    - "&7请遵守服务器规则，祝游戏愉快。"
rules:
  title: "&c服务器规则"
  author: "服务器管理组"
  pages:
    - "&c&l服务器规则\n&r1. 禁止作弊与使用外挂。"
    - "&r2. 禁止恶意 PVP 与刷屏。"
```

> **Each list entry = one book page**, supporting `&` color codes and `\n` line breaks.

### TAB Placeholders

`tab.header` / `tab.footer` support every variable listed in [Placeholder Variables](#placeholder-variables). Common ones:

| Placeholder | Meaning | Placeholder | Meaning |
|-------------|---------|-------------|---------|
| `{player}` | Player's real name | `{balance}` | Balance (shows `N/A` if economy is unavailable) |
| `{nick}` | Display nickname | `{balance_raw}` | Balance as a plain number |
| `{online}` | Online player count | `{time}` | Current time `HH:mm` |
| `{max}` | Max players | `{date}` | Current date `yyyy-MM-dd` |
| `{world}` | Current world | `{group}` / `{prefix}` | Primary group / prefix |
| `{ping}` | Latency (ms) | `{health}` / `{level}` | Health / experience level |

TAB refreshes every 5 seconds.

### Chat Format

With `chat.enabled` turned on, chat is rendered with `chat.format`, which can show the permission group prefix (disabled by default so vanilla chat is untouched):

```yaml
chat:
  enabled: true
  format: "{prefix}&f{name}&7: &f{message}"
```

Supported placeholders: `{prefix}` (group prefix, inherited from the parent when empty), `{group}`, `{name}`, `{nick}`, `{display_name}`, `{message}`.

### Production Recommendations

- Change the default `web.password`
- Restrict port 8080 with a firewall, or put it behind Nginx with HTTPS
- Avoid an empty MySQL password
- Switching storage backends **does not migrate data automatically** — export/import manually first

---

## Economy System

Economy is one of the core modules of this project, consisting of five parts: **currency operations + player market + redeem codes + balance leaderboard + Web management**.

> The entire economy is **fully built in**: balances are stored in this plugin's own tables (`plu_balances` / `balances.yml`). **No Vault and no economy plugin are required.**

```mermaid
flowchart LR
    P[Player] -->|/money /pay /baltop| EM[Built-in Economy Manager]
    P -->|/market list·buy·remove| MK[Player Market]
    P -->|/redeem| RD[Redeem Codes]
    MK -->|charge · settle · tax| EM
    RD -->|redeem credit| EM
    EM --> ST[(plu_balances / balances.yml)]
    WEB[Web Admin Panel] -->|REST API| EM
    WEB --> MK
    WEB --> RD
```

### 1. Enabling & Configuration

Works out of the box with no dependencies. Related config:

```yaml
economy:
  enabled: true            # false disables all economy features (market, redeem codes, leaderboard too)
  currency-name: "金币"     # Currency name shown in messages and on the web
  currency-symbol: ""      # Currency symbol, e.g. "$"; when set, displays as $1,234.56
  decimals: 2              # Decimal places (0-4); balances are rounded to this precision
  starting-balance: 100    # Initial balance granted on first join (0 = disabled)
```

| Scenario | Behavior |
|----------|----------|
| Normal | `/money` and other commands work; the dashboard shows "Built-in economy" in green |
| `enabled: false` | Economy commands report "economy is disabled"; market and redeem codes are unavailable; economy API returns 503 |
| Player joins for the first time | An account is created automatically and `starting-balance` is granted |

> Upgrading from an old version (Vault-based): old balances live in the previous economy plugin and are not imported automatically. Use the "Economy" page in the Web panel to `set` balances per player name, or record them with `/money` and migrate manually.

### 2. Currency Commands

| Command | Aliases | Permission | Description |
|---------|---------|------------|-------------|
| `/money` | `/bal` `/balance` | `plu.money` | View your balance, formatted through the economy `Economy#format` (with currency unit) |
| `/money <player>` | same | `plu.money.others` | View another player's balance (OP by default) |
| `/pay <player> <amount>` | — | `plu.pay` | Transfer money to an online player |
| `/baltop [count]` | `/balancetop` | `plu.baltop` | Balance leaderboard |

**Behavior details**

- `/pay` is player-only; target must be online; **you cannot pay yourself**; amount must be > 0
- Transfer withdraws first then deposits; **insufficient balance fails outright with no deduction**, showing the current balance
- Both sender and receiver receive notifications on success
- `/baltop` only counts players with balance > 0, sorted descending; 10 entries by default, max 50
- Leaderboard results are **cached for 5 minutes** to avoid scanning all offline players each time (the first query may take a moment on large servers)

### 3. Player Market

A GUI shop for free trading between players, settled through the built-in economy.

#### Workflow

```text
List:    hold item -> /market sell <price> -> item is removed from hand and listed
Browse:  /market           -> open GUI, click an item to buy
Manage:  /market my        -> list your own listings (with IDs)
Remove:  /market remove <id> -> item is returned to your inventory
```

#### GUI Layout

```text
┌──────────────────────────────────────────────────┐
│  0   1   2   3   4   5   6   7   8  ...   44     │  45 item slots
├──────────────────────────────────────────────────┤
│ 45[Prev]    ·   ·   49[My Listings]  ·   · 53[Next] │  filled with gray glass panes
└──────────────────────────────────────────────────┘
```

Each listing keeps the original item appearance; lore appends seller, price, ID and "Click to buy".

#### Trading Rules

| Scenario | Behavior |
|----------|----------|
| Buying your own listing | Rejected |
| Inventory full (no empty slot) | Rejected; asks you to free space |
| Insufficient balance | Rejected; shows the required amount |
| Normal purchase | Buyer charged -> tax applied -> seller credited -> item added to inventory -> GUI refreshed |
| Seller online | Receives a "sold + income (with tax note)" notification |
| Seller offline | Income credited directly; visible on next login |
| Remove listing | Ownership is checked (`plu.market.admin` bypasses); rejected if inventory is full |

#### Configuration

```yaml
market:
  tax-percent: 0           # Sales tax (percentage). 5 = 5% per trade, 0 = tax-free
  max-items-per-player: 10 # Max simultaneous listings per player
```

#### Item Fidelity

Listed items are serialized with `BukkitObjectOutputStream` and stored as Base64 in `plu_market.item`, **fully preserving** enchantments, durability, custom names, lore and NBT — they never degrade into blank items.

### 4. Redeem Codes

Used for event giveaways, compensation, or promotions; each code can limit total uses and expiry.

| Command | Permission | Description |
|---------|------------|-------------|
| `/redeem <code>` | `plu.redeem` | Redeem currency, credited instantly (alias `/cdkey`) |
| `/redeem create <code\|#> <amount> [uses] [duration]` | `plu.redeem.admin` | Create a code; `#` generates a random 8-character code |
| `/redeem list` | `plu.redeem.admin` | View all codes, usage counts and expiry |
| `/redeem toggle <code>` | `plu.redeem.admin` | Enable / disable (kept, can be restored anytime) |
| `/redeem delete <code>` | `plu.redeem.admin` | Delete the code and its redemption records |

**Parameter meanings**

| Parameter | Description |
|-----------|-------------|
| Amount | Required, must be > 0 |
| Uses | Total uses across the whole server; `0` = unlimited; default `1` |
| Duration | `7d` / `12h` / `30m` / `1w`; `0` or empty = permanent |
| Code | Stored in uppercase; input is case-insensitive |

**Rules & edge cases**

- **One use per player per code**: the same player can redeem a code only once, independent of the total uses limit (`plu_redeem_uses` composite primary key `code + uuid` enforces this)
- Random code alphabet is `A-HJ-NP-Z2-9` (excluding `0/O/1/I`) to avoid misreading when shared verbally
- Failed redemptions never deduct anything and report the exact reason:

| Message | Trigger |
|---------|---------|
| Redeem code does not exist | Code was not created |
| This redeem code is disabled | `enabled = false` |
| This redeem code has expired | Past expiry time |
| This redeem code has been fully used | Total uses limit reached |
| You have already redeemed this code | Same player redeeming twice |
| Economy is unavailable | `economy.enabled` is `false` |

**Examples**

```text
# First 100 players each get 500, valid for 30 days
/redeem create WELCOME2026 500 100 30d

# Generate a one-time random code, valid for 7 days
/redeem create # 1000 1 7d

# Disable but keep the record (for auditing)
/redeem toggle WELCOME2026
```

### 5. Web Panel & API

**Web panel pages**

| Page | Capabilities |
|------|--------------|
| Economy | Query balances by player name; `set` / `add` / `remove` |
| Player Market | View all listings (seller, item, price, time); delete offending listings |
| Redeem Codes | Create (including random codes), enable / disable, delete; status tags for available / disabled / expired |

**REST API**

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/economy/{player}` | Balance, currency name, and formatted text |
| POST | `/api/economy/{player}/{set\|add\|remove}` | Body `{"amount":100}`; returns latest balance |
| GET | `/api/permissions/{player}` | Primary group, group list, prefix, effective permissions (supports offline players) |
| GET | `/api/groups` | Group list (with parents, children, permission nodes, limits and member counts) |
| POST | `/api/groups` | `{"name":"member","prefix":"&6[MEMBER]","weight":10,"parent":"default"}` |
| PUT | `/api/groups/{name}` | Update `prefix` / `weight` / `parent` (invalid or cyclic parent returns 400) |
| DELETE | `/api/groups/{name}` | Delete group |
| POST | `/api/groups/{name}/permissions` | `{"permission":"plu.fly","action":"add"}` |
| GET | `/api/groups/{name}/players` | Group members (uuid, name, online) |
| POST DELETE | `/api/groups/{name}/players/{player}` | Add / remove player from group (name or UUID) |
| GET | `/api/group-limits` | Limit definitions (key, range, default, page) plus each group's values |
| POST | `/api/group-limits` | `{"group":"member","key":"homes","value":"10"}`; empty `value` clears it (inherit) |
| GET | `/api/player-limits/{player}` | Player overrides, effective values, **sources** (player / group name / default) and limit definitions (name or UUID) |
| POST | `/api/player-limits/{player}` | `{"key":"homes","value":"20"}`; empty `value` removes the override |
| GET | `/api/audit?limit=200` | Recent management actions (time, actor, action, target, detail) |
| POST | `/api/audit` | Clear the audit log (the clear action itself is recorded) |
| GET | `/api/homes/{player}` | Home list and limit |
| GET | `/api/market` | Listing list (includes `available` indicating economy availability) |
| DELETE | `/api/market/{id}` | Delete a listing |
| GET | `/api/redeem` | Redeem code list (includes `expired` flag) |
| POST | `/api/redeem` | `{"code":"WELCOME","amount":500,"maxUses":50,"duration":"30d"}` |
| POST | `/api/redeem/{code}/toggle` | Enable / disable |
| DELETE | `/api/redeem/{code}` | Delete |

Economy endpoints return `503` when the economy is disabled, so callers can distinguish "feature disabled" from "bad parameters".

### 6. Data Storage

| Data | Location |
|------|----------|
| Player balances | `plu_balances`: `uuid / name / balance / updated` |
| Market listings | `plu_market`: `id / seller / seller_name / item / price / created` |
| Redeem code definitions | `plu_redeem_codes`: `code / amount / max_uses / used_count / expires / created / creator / enabled` |
| Redemption records | `plu_redeem_uses`: `code / uuid / used_at` (composite PK prevents duplicates) |

In YAML mode these live in `balances.yml`, `market.yml` and `redeem.yml`. Balance changes update memory immediately; MySQL mode writes straight to the database, while YAML mode flushes every 60 seconds and force-saves on shutdown. **Switching storage backends does not migrate data automatically.**

### 7. Operations Recommendations

- **Tax rate**: `tax-percent` of 3-10 works well as a money sink; 0 makes the market pure circulation
- **Listing limit**: `max-items-per-player` of 5-15 is recommended; too high causes excessive GUI pages and moderation burden
- **Redeem codes**: for bulk giveaways prefer both a total-use limit and an expiry to avoid unlimited claims if a code leaks; after an event use `toggle` instead of delete to keep an audit trail
- **Balance adjustments**: `add` / `set` in the Web panel write directly to the balance table; record the original value with `/money <player>` first
- **Backups**: balances, market listings and redeem codes live in this plugin's tables (or YAML files), so back them up together for a complete restore

---

## Permission Groups

The built-in permission group system replaces LuckPerms: it supports groups, prefixes, weights, and permission nodes, and injects them into Bukkit's permission system when players log in — **no permission plugin required**.

```mermaid
flowchart LR
    G[Group<br/>prefix · weight · nodes] -->|player joins group| P[Player]
    P -->|login| A[PermissionAttachment injection]
    G -->|permission set| A
    A --> B[Bukkit permission check<br/>hasPermission]
    W[Web Panel / /group] --> G
```

### Rules

- A player can belong to multiple groups; the one with the **highest weight** is the primary group (determines displayed prefix)
- **Parent/child inheritance** is supported: a child group automatically gains all permissions of its parent, and inheritance can be nested; setting a parent that would create a cycle is rejected
- Resolution order: higher weight first, and within one group the **child overrides its parent**; the first occurrence of a node wins, so a negated node (`-plu.god`) can override an inherited allow from a lower-weight group or parent
- An empty group prefix falls back to the parent group's prefix; showing prefixes in chat requires `chat.enabled` with a `chat.format` (disabled by default so vanilla chat is untouched)
- Permissions are injected via `PermissionAttachment`; changing groups, permissions, inheritance, or running `/plureload` **immediately reapplies to online members**
- The `default` group cannot be deleted; players without explicit groups belong to `default`
- Group name rules: lowercase letters, digits, underscore, hyphen, max 32 characters; `none` and `-` are reserved and cannot be used as group names
- Permission node validation: an optional `-` negation prefix, the rest limited to `a-z A-Z 0-9 _ - . *`, max 100 characters, and dots may not lead, trail, or repeat (e.g. `plu..fly`); invalid nodes are rejected
- `plu.*` is registered as a wildcard (children `*: true`), so adding `plu.*` to a group grants every PluEssentials permission; `xxx.*` wildcards registered by other plugins work the same way
- Nodes that are not registered on the server can still be saved, but commands and the Web API warn that they likely have no effect, which helps catch typos
- With a database backend, older `plu_groups` tables are migrated automatically (`Database migration` appears in the startup log)

### Group limits

Limits resolve as "highest-weight group → child group → parent group → permission node → config default". Use the **Group limits** button on the matching admin page to edit them per group (leave a field empty to inherit), and changes apply to online players immediately.

| Key | Meaning | Range | Edited on | Default from |
|-----|---------|-------|-----------|--------------|
| `homes` | Home count | 0-1000 | Players page | `home.default-limit` |
| `claims` | Claim count | 0-1000 | Claims page | `claims.max-per-player` |
| `claim-radius` | Claim radius | 1-64 | Claims page | `claims.max-radius` |
| `nickname-length` | Nickname length | 1-32 | Nicknames page | `nickname.max-length` |
| `market-listings` | Market listings | 0-100 | Market page | `market.max-items-per-player` |

Group limits take precedence over the legacy `plu.home.limit.*` nodes and fall back to them when unset. **Per-player overrides** beat group limits: use the "Limits" button on each Players row (leave empty to remove the override). `/group check <player>` prints every effective limit, and `/group limit` shows or sets group limits in game. The player limits dialog labels each value's source (**player override / group / default**). The Groups page shows a "Limits" column and offers a one-click "Grant plu.*". Storage: `groups.<name>.limits` and `player-limits.<uuid>.<key>` in YAML, `plu_groups.limits` and `plu_player_limits` in databases (columns / tables migrated automatically).

### Audit log

Every management action (group create / delete / update, permission add / remove, member add / remove, group limit and player limit changes) is appended to `plugins/PluEssentials/audit.log` (tab separated, trimmed beyond 1 MB). View it in the new **Audit log** page (last 100 / 300 / 1000, filter by actor or keyword, one-click clear which records itself) or via `GET /api/audit?limit=200` / `POST /api/audit`; the actor is `web` or the in-game player name.

### Commands

| Command | Permission | Description |
|---------|------------|-------------|
| `/group list` | `plu.group` | List all groups (weight, prefix, parent, node count) |
| `/group info <group>` | `plu.group` | Group details, inheritance chain, children, member count and all nodes |
| `/group members <group>` | `plu.group` | List group members (online / offline) |
| `/group perms <group>` | `plu.group` | Direct nodes plus nodes inherited from each parent group |
| `/group limit <group> [<key> <value\|none>]` | `plu.group.admin` | Show group limits (with inheritance source), or set / clear one (`none` = inherit) |
| `/group check [player]` | `plu.group` | Player groups, primary group, inheritance chain, effective permission count and limits |
| `/group create <group> [prefix] [weight] [parent]` | `plu.group.admin` | Create a group |
| `/group delete <group>` | `plu.group.admin` | Delete a group (`default` is protected; children lose the inheritance) |
| `/group prefix <group> [prefix]` | `plu.group.admin` | Set prefix; empty clears it (falls back to parent prefix) |
| `/group weight <group> <weight>` | `plu.group.admin` | Set weight (primary group and permission priority) |
| `/group parent <group> [parent\|none]` | `plu.group.admin` | View / set inheritance; `none` clears it |
| `/group perm <group> <add\|remove> <node>` | `plu.group.admin` | Add / remove a permission node |
| `/group add <player> <group>` | `plu.group.admin` | Add a player to a group |
| `/group remove <player> <group>` | `plu.group.admin` | Remove a player from a group |

Aliases: `/groups`, `/rank`. Sub-commands, group names and permission nodes support tab completion.

### Example

```text
# Create a member group: gold prefix + weight 10
/group create member &6[MEMBER] 10
/group perm member add plu.fly
/group perm member add plu.home.limit.member
/group perm member add plu.*          # grants every PluEssentials permission (registered wildcard)
/group add Steve member

# Create a staff group inheriting member (add only extra nodes)
/group create staff &e[STAFF] 5 member
/group perm staff add plu.kit.premium
/group add Alex staff

# Inspect inheritance and members
/group info staff
/group perms staff                 # direct nodes plus nodes inherited from each parent
/group members member
/group check Alex
```

### Coexistence with LuckPerms

Both can be installed at the same time, but that creates two permission sources: LuckPerms evaluates directly, while this plugin appends through permission attachments. Keep only one as the authoritative source to avoid inconsistent configuration of the same node.

---

## Recharge System

Player recharge -> WeChat Pay -> automatic in-game currency delivery. Uses **WeChat Pay APIv3 JSAPI (Official Account Payment)** by default; setting `wechatpay.mock` to `true` enables **mock payment** for testing the flow first.

> `wechatpay.mock` is the only mode switch: setting it to `false` requires complete merchant credentials (if anything is missing, recharge stays unavailable and logs a console warning). It **never falls back to mock payment automatically**, preventing players from self-approving free currency when credentials are misconfigured.

### Recharge Flow

1. The player runs `/charge` in-game to get a **6-digit bind code** (valid for 10 minutes) and the recharge page URL.
2. Open `https://your-domain/pay` in WeChat and enter the bind code.
3. On first entry, redirect to WeChat OAuth (`snsapi_base`); the server exchanges it for the player's `openid`.
4. Choose a package -> the server creates a JSAPI order at the package price -> WeChat cashier payment.
5. WeChat calls back `/api/pay/notify` -> verify signature, decrypt, idempotent delivery -> the player receives an in-game credit notice if online.

```text
In-game /charge          Open /pay in WeChat        WeChat Pay            Callback delivery
   │                       │                      │                   │
   ├─ bind code + URL ────▶ ├─ enter bind code ───▶ ├─ cashier ────────▶ ├─ decrypt/verify
   │                       ├─ OAuth -> openid      │                   ├─ mark order PAID
   │                       ├─ choose package/order │                   └─ credit balance
```

### WeChat Pay Setup Steps

#### 0. Prerequisites

| Item | Requirement |
|------|-------------|
| Official Account | **Verified Service Account** (Subscription Accounts cannot enable JSAPI Pay) |
| Merchant ID | Regular merchant with completed entity verification and settlement account |
| Domain | ICP-filed, publicly reachable, with an HTTPS certificate |
| Server | Public IP with port 443 accessible |
| Plugin | Web panel started (default `0.0.0.0:8080`) |

#### 1. Official Account: Get AppID / AppSecret

1. Log in to [WeChat Official Accounts Platform](https://mp.weixin.qq.com).
2. **Settings & Development -> Basic Configuration**:
   - Record the **AppID** (looks like `wx1234567890abcdef`).
   - Generate / reset the **AppSecret** (shown only once; save it immediately).
3. On the same page, add the server's public IP to the **IP Whitelist** (required for OAuth openid exchange).

#### 2. Official Account: Configure OAuth Domain

1. **Settings & Development -> Account Settings -> Function Settings -> Web Authorization Domain**.
2. Enter the domain **without `https://`, port, or path**:

   ```text
   mc.example.com
   ```

3. Download `MP_verify_xxxxxx.txt` and make sure the following URL serves its contents:

   ```text
   https://mc.example.com/MP_verify_xxxxxx.txt
   ```

4. Click Save.

Two ways to serve the verification file:

- **Nginx**: a dedicated `location` pointing to the file directory;
- **Plugin external dir**: put the file in a directory and set `web.external-web-dir` to that directory so the plugin serves it directly.

#### 3. Merchant Platform: Bind AppID, Enable JSAPI

Log in to [WeChat Pay Merchant Platform](https://pay.weixin.qq.com).

1. **Product Center -> AppID Account Management -> Associate AppID**:
   - Enter the Official Account AppID from step 1;
   - Confirm the association in the Official Account backend;
   - Make sure the status shows **Active**.
2. **Product Center -> My Products -> JSAPI Pay**: confirm it is enabled.
3. **Product Center -> Development Configuration -> JSAPI Pay Authorization Directory**:
   - Recommended root directory: `https://mc.example.com/`
   - Or the pay page directory: `https://mc.example.com/pay/`
   - Must be HTTPS, no query parameters, up to 5 entries, and must match the URL players actually open.

#### 4. Merchant Platform: mchid, APIv3 Key, Merchant Certificate

**Merchant ID (mchid)**: **Account Center -> Merchant Info**; record the merchant ID (looks like `1900000000`).

**APIv3 key**: **Account Center -> API Security -> APIv3 Key -> Set**:

- Must be **32 characters** of letters + digits;
- Save it immediately after setting; enter it as `api-v3-key` in the plugin.

**Merchant API certificate**: **Account Center -> API Security -> API Certificate -> Apply for Certificate**:

1. Use the WeChat Pay Certificate Tool to generate a certificate request;
2. Download `apiclient_cert.pem` and `apiclient_key.pem`;
3. Record the **certificate serial number** (shown on the merchant platform page or via command):

   ```powershell
   openssl x509 -in apiclient_cert.pem -noout -serial
   ```

   Output looks like `serial=3A7B9C...`; enter **only the hex after `=`**, without `serial=`.

> The plugin requires the private key to be **PKCS#8 PEM** (header `-----BEGIN PRIVATE KEY-----`).
> If the header is `-----BEGIN RSA PRIVATE KEY-----`, convert it first:
>
> ```powershell
> openssl pkcs8 -topk8 -inform PEM -in apiclient_key.pem -outform PEM -nocrypt -out apiclient_key_pkcs8.pem
> ```
>
> Then point `private-key-path` to the converted file.

**Platform certificate / WeChat Pay public key (optional, for callback signature verification)**:

- Existing merchants: **Account Center -> API Security -> Platform Certificate**, download `wechatpay_xxx.pem`, set `platform-cert-path`.
- New merchants that only provide the "WeChat Pay Public Key + Public Key ID": public-key verification is not supported by the current version; leave `platform-cert-path` empty for now:
  - Callbacks are still decrypted with the APIv3 key using AES-GCM;
  - However WeChat-side signatures are not verified.

#### 5. Place Credential Files

Put the files at:

```text
plugins/PluEssentials/apiclient_key.pem
plugins/PluEssentials/wechatpay_platform.pem   # optional
```

Tighten permissions on Linux:

```bash
chmod 600 plugins/PluEssentials/apiclient_key.pem
```

Never commit them to Git or place them in a web-accessible directory.

#### 6. Edit config.yml

```yaml
wechatpay:
  enabled: true
  mock: false
  app-id: "wx1234567890abcdef"
  app-secret: "Official Account AppSecret"
  mch-id: "1900000000"
  cert-serial-no: "3A7B9C..."            # without serial=
  private-key-path: "apiclient_key.pem"  # relative to plugin data folder
  api-v3-key: "32-character APIv3 key"
  notify-url: "https://mc.example.com/api/pay/notify"
  public-base-url: "https://mc.example.com"
  platform-cert-path: ""                 # set wechatpay_platform.pem if you have a platform cert
  description: "Minecraft server recharge"
```

| Setting | Requirement |
|---------|-------------|
| `notify-url` | Public HTTPS, port 443, **no query parameters**; path fixed to `/api/pay/notify` |
| `public-base-url` | Public HTTPS root URL, **no trailing `/`** |
| `private-key-path` | Relative to `plugins/PluEssentials/`; absolute path also supported |
| `cert-serial-no` | Merchant API certificate serial number, not the platform certificate serial |
| `api-v3-key` | Must be 32 characters |
| `description` | Keep within 127 bytes recommended |

> **Restart the server** after first configuring or replacing certificates; `/plureload` does not clear the cached private key.
> If `public-base-url` is empty it falls back to `http://127.0.0.1:<web.port>`, suitable only for local testing — WeChat clients cannot reach it.

#### 7. Configure an HTTPS Reverse Proxy

The plugin's web server is HTTP while WeChat requires HTTPS; use an Nginx reverse proxy:

```nginx
server {
    listen 443 ssl;
    server_name mc.example.com;

    ssl_certificate     /etc/nginx/certs/mc.example.com.pem;
    ssl_certificate_key /etc/nginx/certs/mc.example.com.key;

    # Official Account web authorization domain verification file
    location = /MP_verify_xxxxxx.txt {
        root /var/www/verify;
    }

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-Proto https;
    }
}
```

Expose only port 443 in the firewall; never expose 8080 to the public internet.

#### 8. Verify the Flow

1. Restart the server and confirm in the console:
   - `[PluEssentials] Web admin panel running at ...`
   - No warnings such as `WeChat Pay: 私钥解析失败`.
2. Open `https://mc.example.com/pay` in WeChat; the page **must not** show the "Mock payment mode" badge.
3. Run `/charge` in-game to get a 6-digit bind code.
4. Enter the bind code on the recharge page -> choose a package -> should redirect to WeChat authorization -> open the WeChat cashier.
5. After payment succeeds:
   - The page polls and shows recharge success;
   - Console logs `Recharge paid: ...`;
   - The player receives an in-game credit notice;
   - The order status in the Web panel "Recharge" page becomes `PAID`.

Quickly check whether the callback URL is reachable:

```powershell
curl.exe -i https://mc.example.com/pay
curl.exe -i -X POST https://mc.example.com/api/pay/notify
```

The second request returning a 400 JSON is normal (no signature) and confirms the URL is reachable.

#### 9. Common Errors

| Symptom | Cause | Fix |
|---------|-------|-----|
| Recharge page still shows "Mock payment mode" | `mock: true` | Set `mock: false` and verify `enabled`, `app-id`, `app-secret`, `mch-id`, `cert-serial-no`, `api-v3-key` (32 chars), `notify-url`, and that the private key parses |
| Recharge page says recharge is currently disabled | `wechatpay.enabled: false`, or `mock: false` with incomplete credentials | Complete credentials and `/plureload`; the console logs the exact missing key/config reason |
| Log `私钥解析失败` | Private key is not PKCS#8 | Convert with `openssl pkcs8`, then point to the converted file |
| WeChat order returns 401 / signature error | Serial number or private key mismatch | `cert-serial-no` must match the merchant certificate for the current private key |
| OAuth `redirect_uri` error | OAuth domain not configured or mismatched | Configure `mc.example.com` in the Official Account backend and use the same domain in `public-base-url` |
| `Current page URL is not registered` | JSAPI authorization directory mismatch | Set directory to `https://mc.example.com/` or `https://mc.example.com/pay/` |
| Cannot open `/pay` inside WeChat | Domain not filed / HTTPS broken / proxy issue | Test with a phone browser and WeChat separately |
| Payment succeeded but not credited | Callback did not arrive or signature failed | Check `notify-url` public reachability, HTTPS, 443, no parameters; if the order is `PENDING`, confirm it manually in the panel |
| Callback 400 `signature verification failed` | Wrong platform certificate | Use the correct platform certificate, or leave it empty temporarily |
| Callback 400 amount mismatch | Order amount vs received amount mismatch | Check package price and order; pricing always comes from server packages |
| OAuth openid exchange failed | Wrong AppSecret or IP not whitelisted | Reset AppSecret and add the server's public IP |

#### 10. Pre-Launch Security Checklist

- `mock: false` to prevent players from self-approving free currency; incomplete credentials leave recharge unavailable instead of falling back to mock
- Private key and APIv3 key stored locally only with `600` permissions
- HTTPS everywhere; port 8080 not exposed to the public
- Configure the platform certificate to enable callback signature verification
- `notify-url` uses a fixed domain with no parameters
- Rotate the APIv3 key and merchant certificate regularly
- Refund policy for recharged currency is up to your operations rules; the plugin does not refund automatically

### Recharge Packages

Packages are stored in `plugins/PluEssentials/pay-packages.yml` and can also be managed in the Web panel under "Recharge":

```yaml
packages:
  - id: p100
    name: "100 金币"
    price-fen: 100      # In fen; 100 = 1.00 CNY
    coins: 100          # In-game currency credited
    enabled: true
```

| Field | Description |
|-------|-------------|
| `id` | Unique ID, letters and digits |
| `name` | Display name |
| `price-fen` | Price in fen, limited by `recharge.min-fen` / `max-fen` |
| `coins` | Currency amount credited |
| `enabled` | Whether the package is offered |

### Mock Payment

With `wechatpay.mock: true`, WeChat is not called and OAuth is not needed: the player enters a bind code -> chooses a package -> the page shows "Confirm payment (test)" -> clicking delivers the currency. Useful for verifying orders, crediting, and panel records. **For test environments only** — set it to `false` and configure complete merchant credentials before launch; when `mock: false`, incomplete credentials never re-enable mock payment.

### Web Panel & API

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/pay` | Recharge status, packages, latest 200 orders (admin) |
| POST / PUT | `/api/pay/packages`, `/api/pay/packages/{id}` | Create / update package |
| DELETE | `/api/pay/packages/{id}` | Delete package |
| POST | `/api/pay/orders/{no}/confirm` | Manual delivery confirmation (make-up delivery) |
| GET | `/api/pay/public/packages` | Public package list (no token) |
| POST | `/api/pay/public/create` | Create order (bind code + package) |
| GET | `/api/pay/public/status?order=` | Query order status |
| POST | `/api/pay/public/mock-confirm` | Mock payment confirmation (mock mode only) |
| POST | `/api/pay/notify` | WeChat Pay callback (no token) |

### Security Notes

- Amounts and coin quantities always come from **server package config**; clients can only send the package ID.
- Bind codes are single-use and expire in 10 minutes; each `/charge` invalidates the old code.
- Order delivery is idempotent: duplicate callbacks never credit twice.
- Callback amounts are compared against the order amount; mismatches reject delivery and are logged.
- Always enable HTTPS in production and configure `platform-cert-path` for callback signature verification.

---

## Chinese Nicknames & Chinese IDs

### Chinese Nicknames

Nicknames only affect the **display layer** (chat, TAB, `{nick}` placeholder); the real login name is unchanged, so vanilla clients can use them.

| Command | Permission | Description |
|---------|------------|-------------|
| `/nick <nickname>` | `plu.nick` | Set your own nickname |
| `/nick` | `plu.nick` | View your current nickname |
| `/nick reset` | `plu.nick` | Clear your nickname |
| `/nick <player> <nickname>` | `plu.nick.others` | Set another player's nickname |
| `/nick reset <player>` | `plu.nick.others` | Clear another player's nickname |

- Nickname length is controlled by `nickname.max-length` (default 16 characters; a Chinese character counts as 1).
- Using `&` color codes requires `plu.nick.color`; otherwise they are stripped automatically.
- The Web panel "Nicknames" page lets you search player names and set / clear nicknames.
- `tab.header` / `tab.footer` support the `{nick}` placeholder.

### Genuine Chinese Game Names

The vanilla Minecraft client username field only allows `a-z 0-9 _`; **a server plugin cannot bypass that client restriction on its own**. To use Chinese in-game IDs, one of the following is required:

1. A modified client / launcher that supports Chinese usernames; or
2. Connecting through a proxy that supports Chinese IDs (with online-mode disabled).

What this plugin provides is **full-chain UTF-8 compatibility**:

- Database connections use `useUnicode=true&characterEncoding=UTF-8`; player names are stored in UTF-8.
- Command arguments, Web API, `/seen`, bans, economy, claims, etc. all treat names as strings and do not assume ASCII.
- With `compat.allow-non-ascii-names: true`, non-ASCII names are not rejected at login.
- Player resolution checks this plugin's records first, then online / offline players, so Chinese names work with `/pay`, `/ban`, `/nick`, etc.

> If you only need Chinese display, **`/nick` is the most reliable solution** and works regardless of client or server limitations.

---

## Custom Menus

Menus are stored in `plugins/PluEssentials/menus.yml` and can be edited visually in the Web panel under "Custom Menus" (permissions, sounds, left/right-click actions, visual options, NBT tags, give-on-click, short commands and bound items).

```yaml
menus:
  main:
    title: "&8&l服务器菜单"
    size: 27              # 9-54, must be a multiple of 9
    permission: ""        # Permission required to open; empty means only plu.menu
    open-sound: "UI_BUTTON_CLICK"   # Sound played when opening (optional)
    # ---- Menu bindings (optional) ----
    bind:
      command: shop       # Typing /shop opens this menu directly
      aliases:            # Optional aliases; /st also opens it
        - st
      item:               # Right-clicking an item matching material + all NBT tags opens the menu
        material: COMPASS
        name: "&6Quick Menu"
        lore:
          - "&7Right-click to open the server menu"
          - "&8Does not trigger while sneaking"
        amount: 1
        nbt:
          menu: main      # NBT tag to write/match; default namespace is pluessentials
    items:
      - slot: 11
        material: COMPASS
        name: "&aTeleport"
        lore:
          - "&7Click to teleport to spawn"
        amount: 1
        permission: ""
        commands:
          - "spawn"
        left-commands:    # Optional: left-click-only commands; falls back to commands if empty
          - "spawn"
        right-commands:   # Optional: right-click-only commands; falls back to commands if empty
          - "say You right-clicked the teleport icon"
        sound: "UI_BUTTON_CLICK"   # Click sound; supports sound-volume / sound-pitch
        sound-volume: 1.0
        sound-pitch: 1.2
        open: ""          # Enter a menu id to open a submenu
        close: false
      - slot: 13
        material: DIAMOND
        name: "&bMenu Key"
        lore:
          - "&7Click to receive the bound item"
        nbt:              # NBT tags written to this item (PersistentDataContainer)
          menu: main
          tier: 1
        give: true        # Give this item (with NBT) to the player on click
        glow: true        # Enchantment glint
        custom-model-data: 1001   # Custom model data (applies when > 0)
      - slot: 15
        material: PLAYER_HEAD
        skull-owner: "Notch"      # Skull skin (PLAYER_HEAD only)
        name: "&eServer Rules"
        commands:
          - "rules"
```

### Menu Fields

| Field | Description |
|-------|-------------|
| `title` | Menu title; supports `&` colors and [placeholder variables](#placeholder-variables) |
| `size` | Grid size (rows x 9), 9-54 and a multiple of 9 |
| `permission` | Permission required to open; empty means only `plu.menu`. Applies to `/menu`, bound short commands, bound items, and NPC menu actions |
| `open-sound` | Sound played when opening (e.g. `UI_BUTTON_CLICK`, `ENTITY_EXPERIENCE_ORB_PICKUP` or `minecraft:ui.button.click`) |

### Menu Item Fields

| Field | Description |
|-------|-------------|
| `slot` | Slot 0-53 |
| `material` | Bukkit material name, e.g. `COMPASS`, `DIAMOND`, `PLAYER_HEAD` |
| `name` / `lore` | Display name and lore; support `&` colors and [placeholder variables](#placeholder-variables) |
| `amount` | Item amount 1-64 |
| `permission` | Empty means visible / clickable by everyone; without permission the slot is hidden |
| `commands` | Commands run on click, one per line; `console:` prefix runs as console; supports [placeholder variables](#placeholder-variables) |
| `left-commands` | Left-click-only commands; falls back to `commands` when empty |
| `right-commands` | Right-click-only commands; falls back to `commands` when empty |
| `open` | Menu id to open on click (supports multi-level menus) |
| `close` | Whether to close the GUI on click |
| `nbt` | NBT tags written to the item (key-value pairs); included both in the icon and when given via `give` |
| `give` | When `true`, clicking gives this item (with NBT) to the player; drops at their feet if the inventory is full |
| `sound` | Click sound name, e.g. `UI_BUTTON_CLICK`; supports `sound-volume` (0-5, default 1) and `sound-pitch` (0.1-2, default 1) |
| `glow` | When `true`, the item has an enchantment glint |
| `custom-model-data` | Custom model data (applies when greater than 0) |
| `skull-owner` | Player name for the skull skin (`PLAYER_HEAD` only) |

**Interaction details**

- Only **left-click / right-click** are handled (Shift + left/right also works); number keys, drop key, double-click, offhand swap, etc. do not trigger menu actions.
- Left-click prefers `left-commands`, right-click prefers `right-commands`, falling back to `commands` when unset; `give`, `open`, `close` and `sound` are shared by both buttons.
- If the menu `permission` is not satisfied, `/menu <id>`, bound short commands and right-clicking bound items all report "menu does not exist or no permission"; `/menu list` only lists menus the sender may open.

### Menu Bindings: Short Commands & NBT Items

| Field | Description |
|-------|-------------|
| `bind.command` | Bind a short command (e.g. `shop`) so typing `/shop` opens this menu; only `a-z0-9_-`, max 32 characters |
| `bind.aliases` | Command alias list (a comma- or space-separated string is also accepted) |
| `bind.item.material` | Material of the bound item; empty matches by NBT only (`/menu item` defaults to `PAPER`) |
| `bind.item.name` / `lore` / `amount` | Display name, lore and amount of the bound item |
| `bind.item.nbt` | NBT tags to match and write; if empty and `material` is set, matching is by material only |

**NBT tag rules**

- Uses Bukkit's standard `PersistentDataContainer` (stored in vanilla `minecraft:custom_data` under `PublicBukkitValues`); no NMS needed, compatible with 26.1 and 1.21.3+.
- Keys default to the `pluessentials` namespace; to match tags from other plugins / vanilla write `namespace:key`, e.g. `itemsadder:custom_id`, `minecraft:foo` (keys are lowercased).
- Value types are inferred automatically: `true`/`false` -> boolean, integer -> int, decimal -> double, otherwise string; wrap in quotes (e.g. `"007"`) to force a string.
- Matching compares loosely by type (`1`, `1.0`, `"1"` are treated as the same numeric value); all listed tags must match for a hit.

**Usage**

- Bound item: players **right-click** while holding a matching item to open the menu (does not trigger while sneaking, so blocks can still be placed normally); admins can also use `/menu item <menu-id> [player]` (`plu.menu.admin`) to give the bound item directly.
- Bound command: saving the menu / reloading registers short commands like `/shop` automatically; conflicts with existing commands or other menus are skipped with a console warning; opening requires `plu.menu`.
- Menu titles, item `name` / `lore`, bound item name and lore, and `commands` all support [placeholder variables](#placeholder-variables).
- Player commands: `/menu [id]` (default `main`), `/menu list`, `/menu help`.
- Admin commands: `/menu reload`, `/menu create <id> [size]`, `/menu delete <id>`, `/menu open <id> [player]`, `/menu item <id> [player]` (permission `plu.menu.admin`).

---

## Shortcuts

Global custom shortcuts are stored in `plugins/PluEssentials/shortcuts.yml` and can also be managed visually in the Web panel under "Shortcuts". Once defined they are registered directly as Bukkit commands (e.g. `/m`) with no need to edit `plugin.yml`.

```yaml
shortcuts:
  m:                          # Command name; players type /m (a-z0-9_-, max 32)
    description: "Open the main menu"   # Optional, shown in /shortcut list
    aliases:                  # Optional aliases; /mm triggers the same shortcut
      - mm
    permission: "plu.menu"    # Optional permission node; empty means only plu.shortcut
    cooldown: 3               # Optional cooldown in seconds (players only)
    commands:                 # Run in order, one per line
      - "menu main"           # Run as the player
      - "console: say Welcome {player} to the server"
  s:
    description: "Return to spawn"
    permission: "plu.spawn"
    cooldown: 5
    commands:
      - "spawn"
```

| Field | Description |
|-------|-------------|
| Top-level key | Shortcut name, i.e. the command name; only `a-z0-9_-`, max 32 characters (use `description` for in-game help text) |
| `description` | Description text shown in `/shortcut` |
| `aliases` | Extra command names sharing the same cooldown and permission |
| `permission` | Permission node; empty requires only `plu.shortcut` (available to everyone by default) |
| `cooldown` | Cooldown in seconds, applies to players only |
| `commands` | List of commands executed in order |

**Command rules**

- Lines without a prefix run **as the player** (`performCommand`, no leading `/` needed); lines starting with `console:` run **as the console** (e.g. `console: give {player} diamond 1`, `console: say Welcome {player}`).
- When the console runs a shortcut, lines without `console:` also run as console, making backend testing easier.
- Supports [placeholder variables](#placeholder-variables) (`{player}`, `{nick}`, `{world}`, `{x}`/`{y}`/`{z}`, `{balance}`, `{online}`, `{time}`, etc.), plus `{shortcut}` inside shortcuts.
- Built-in loop protection: shortcut A calling B and B calling A is blocked and logged; max nesting depth is 8.
- Conflicts with existing commands (e.g. `spawn`, `menu`) or other shortcuts / menu-bound commands are skipped with a console warning; after editing use `/shortcut reload` or `/plureload`.

**Commands & permissions**

| Command | Permission | Description |
|---------|------------|-------------|
| `/shortcut` (`/shortcut list`) | `plu.shortcut` | List shortcuts the sender may use |
| `/shortcut reload` | `plu.shortcut.admin` | Reload `shortcuts.yml` and re-register shortcuts |
| `/<shortcut>` / `/<alias>` | The shortcut's `permission`, default `plu.shortcut` | Run the shortcut's mapped commands |

- Master switch: `shortcuts.enabled` in `config.yml` (default `true`); when disabled shortcuts are not registered and `/shortcut` reports that the feature is disabled.
- A commented `shortcuts.yml` is generated on first start (default `shortcuts: {}`).

---

## Placeholder Variables

Menu titles, item names / lore, click commands, bound item names and lore, shortcuts, NPC actions, command signs, and TAB header/footer share the same variable set. Replacement happens before color code conversion, so it can be combined with `&` color codes.

| Variable | Description | Example |
|----------|-------------|---------|
| `{player}` | Player's real name (`CONSOLE` for console) | `Steve` |
| `{nick}` | Display nickname (real name if none) | `Alex` |
| `{uuid}` | Player UUID | `069a79f4-...` |
| `{world}` | Current world name | `world` |
| `{x}` / `{y}` / `{z}` | Block coordinates | `120` / `64` / `-30` |
| `{health}` | Current health | `20` |
| `{max_health}` | Max health | `20` |
| `{food}` | Food level | `20` |
| `{level}` | Experience level | `30` |
| `{gamemode}` | Game mode (lowercase) | `survival` |
| `{ping}` | Latency (ms) | `42` |
| `{balance}` | Balance with currency unit, same as `/money` (`N/A` if economy disabled) | `100.00 Coins` |
| `{balance_raw}` | Balance as a plain number (suitable for command arguments) | `100.00` |
| `{group}` | Primary permission group name | `member` |
| `{prefix}` | Primary group prefix (with color codes) | `§6[MEMBER] ` |
| `{online}` | Current online players | `5` |
| `{max}` | Max players | `20` |
| `{time}` | Current time `HH:mm` | `21:30` |
| `{date}` | Current date `yyyy-MM-dd` | `2026-12-24` |
| `{datetime}` | Current date-time `yyyy-MM-dd HH:mm:ss` | `2026-12-24 21:30:00` |
| `{shortcut}` | Current shortcut name (shortcuts only) | `m` |

Notes:

- When executed by console or a non-player sender, player-related variables (`{uuid}`, `{world}`, `{x}`, etc.) become empty strings, `{player}` is the sender name (e.g. `CONSOLE`), `{balance}` is `N/A` and `{balance_raw}` is `0`.
- Variable values may contain spaces (e.g. Chinese nicknames); harmless in display text, but when used in command arguments make sure the command syntax accepts them (e.g. chat messages or titles).
- Example: `console: say Welcome {player} ({nick}) to {world}, balance {balance}`; bound item names given by `menu item` can also use `{player}`.

---

## NPC System

Supports **built-in entity NPCs** (zero dependencies) and **Citizens player-skin NPCs** (optional).

| Type | Description |
|------|-------------|
| `villager` | Villager (default, built-in) |
| `armor_stand` | Armor stand (built-in) |
| `zombie` / `skeleton` / `blaze` | Other built-in mobs |
| `player` | Player-skin NPC, requires Citizens; falls back to villager when not installed |

### Commands (`plu.npc.admin`)

| Command | Description |
|---------|-------------|
| `/npc create <name> [type]` | Create an NPC at your current position |
| `/npc remove <id>` | Delete an NPC |
| `/npc list` | List all NPCs |
| `/npc tp <id>` | Teleport to an NPC |
| `/npc action <id> <command\|console\|menu\|message> <value>` | Set the right-click action |
| `/npc rename <id> <name>` | Rename and respawn |
| `/npc skin <id> <premium-player-name>` | Set skin (Citizens only) |

### Actions

- `command`: run a command as the player; supports [placeholder variables](#placeholder-variables).
- `console`: run a command as the console; supports [placeholder variables](#placeholder-variables).
- `menu`: open a custom menu; the value is the menu id.
- `message`: send a message directly; supports `&` colors and [placeholder variables](#placeholder-variables).

NPC data is stored in `plugins/PluEssentials/npcs.yml` (or MySQL `plu_npcs`); entities are removed on shutdown and respawned from records on startup to avoid duplicates. The Web panel "NPCs" page can create, edit actions, and delete NPCs, and shows whether Citizens is installed.

---

## Command Signs

Turn right-clicked signs into command buttons: `/cmdsign` (permission `plu.cmdsign.admin`).

| Command | Description |
|---------|-------------|
| `/cmdsign add <command...>` | Create while looking at a sign (within 6 blocks) |
| `/cmdsign remove` | Remove the command sign you are looking at |
| `/cmdsign perm <node\|none>` | Set / clear the usage permission |
| `/cmdsign info` | Show the configuration of the sign you are looking at |
| `/cmdsign list` | List all command signs |

- Commands support [placeholder variables](#placeholder-variables).
- The `console:` prefix runs as console, e.g. `/cmdsign add console:say Welcome {player} to {world}`.
- With `cmdsigns.write-label: true`, the first three sign lines are rewritten to `[Command] /<command> Right-click` on creation.
- No permission means everyone can use it; when set, players need that permission node.
- Data is stored in `signs.yml` (or MySQL `plu_signs`); the Web panel "Command Signs" page can view / add / delete entries.

---

## Commands

> Convention: `<arg>` is required, `[arg]` is optional; messages support `&` color codes.
> Detailed usage and permissions are in the collapsible blocks below.

<details open>
<summary><b>Player Commands</b></summary>

| Command | Permission | Description |
|---------|------------|-------------|
| `/homes` | `plu.homes` | List your homes |
| `/home [name]` | `plu.home` | Teleport to a home, default `home` |
| `/sethome [name]` | `plu.sethome` | Set a home |
| `/delhome <name>` | `plu.delhome` | Delete a home |
| `/tpa <player>` | `plu.tpa` | Request teleport to a player |
| `/tpaccept` / `/tpdeny` | `plu.tpa` | Accept / deny request |
| `/back` | `plu.back` | Return to your death location |
| `/kit [name]` | `plu.kit` | Claim a kit; omit to list |
| `/spawn` | `plu.spawn` | Teleport to spawn |
| `/warp [name]` | `plu.warp` | Teleport to a warp; omit to list |
| `/money [player]` | `plu.money` / `plu.money.others` | Query balance (alias `/bal`) |
| `/pay <player> <amount>` | `plu.pay` | Transfer money |
| `/baltop [count]` | `plu.baltop` | Balance leaderboard (default 10, cached 5 minutes) |
| `/market` | `plu.market` | Open market GUI (alias `/ah`) |
| `/market sell <price>` | `plu.market` | List the item in your hand |
| `/market my` | `plu.market` | Your listings |
| `/market remove <id>` | `plu.market` | Remove a listing and get the item back |
| `/claim create [radius]` | `plu.claim` | Create a claim (default radius 5) |
| `/claim list` | `plu.claim` | Your claims |
| `/claim remove <id>` | `plu.claim` | Delete a claim |
| `/claim info` | `plu.claim` | Show claim ownership at your location |
| `/news` | `plu.news` | Announcements (book UI, alias `/announcements`) |
| `/rules` | `plu.rules` | Rules (book UI) |
| `/register <password>` | — | Register (4-32 chars, logs in automatically) |
| `/login <password>` | — | Log in |
| `/redeem <code>` | `plu.redeem` | Redeem currency (alias `/cdkey`) |
| `/nick <nickname>` | `plu.nick` | Set a Chinese nickname; `/nick reset` clears |
| `/charge` | `plu.charge` | Get a recharge bind code; `/charge list` shows packages |
| `/menu [id]` | `plu.menu` | Open a custom menu; `/menu list` lists available menus, `/menu help` shows help; `/<bind.command>` short commands also open it |
| `/shortcut [list]` | `plu.shortcut` | List available global shortcuts |

</details>

<details>
<summary><b>Admin Commands</b></summary>

| Command | Aliases | Permission | Description |
|---------|---------|------------|-------------|
| `/fly [player]` | — | `plu.fly` | Toggle flight |
| `/gamemode <mode> [player]` | `/gm` | `plu.gamemode` | survival / creative / adventure / spectator or 0-3 |
| `/heal [player]` | — | `plu.heal` | Full health, food, and extinguish |
| `/feed [player]` | — | `plu.feed` | Full food and saturation |
| `/god [player]` | — | `plu.god` | Toggle invulnerability |
| `/vanish [player]` | `/v` | `plu.vanish` | Toggle vanish |
| `/speed <1-10> [player]` | — | `plu.speed` | Set walk / fly speed |
| `/clear [player]` | `/ci` | `plu.clear` | Clear inventory |
| `/invsee <player>` | — | `plu.invsee` | View and edit inventory (session lock) |
| `/enderchest [player]` | `/ec` | `plu.enderchest` | View ender chest |
| `/ban <player> [reason]` | — | `plu.ban` | Permanent ban |
| `/tempban <player> <duration> [reason]` | — | `plu.ban` | Temporary ban |
| `/unban <player>` | — | `plu.ban` | Unban |
| `/banlist` | — | `plu.ban` | Ban list |
| `/ipban <ip\|player> [reason]` | — | `plu.ipban` | IP ban (online player name resolves to IP) |
| `/ipunban <ip>` | — | `plu.ipban` | Unban IP |
| `/ipbanlist` | — | `plu.ipban` | IP ban list |
| `/whitelist <on\|off\|add\|remove\|list> [player]` | `/wl` | `plu.whitelist` | Manage whitelist |
| `/chatlog [count\|keyword]` | — | `plu.chatlog` | Chat log: number = count, text = search |
| `/seen <player>` | — | `plu.seen` | First login / last online / total playtime |
| `/sudo <player> <command>` | — | `plu.sudo` | Force a player to run a command |
| `/healall` / `/feedall` | — | `plu.healall` / `plu.feedall` | Heal / feed all players |
| `/broadcast <message>` | `/bc` | `plu.broadcast` | Server-wide broadcast |
| `/setspawn` | — | `plu.setspawn` | Set spawn |
| `/setwarp <name>` | — | `plu.setwarp` | Create a warp |
| `/delwarp <name>` | — | `plu.delwarp` | Delete a warp |
| `/plureload` | — | `plu.reload` | Reload config and all managers |
| `/group <list\|info\|members\|create\|delete\|prefix\|weight\|parent\|perm\|add\|remove\|check>` | `/rank` | `plu.group` / `plu.group.admin` | Built-in permission group management |
| `/redeem create <code\|#> <amount> [uses] [duration]` | — | `plu.redeem.admin` | Create redeem code |
| `/redeem list` / `toggle` / `delete` | — | `plu.redeem.admin` | Redeem code management |
| `/npc create <name> [type]` | — | `plu.npc.admin` | Create NPC at your position |
| `/npc remove <id>` / `list` / `tp <id>` | — | `plu.npc.admin` | NPC delete / list / teleport |
| `/npc action <id> <command\|console\|menu\|message> <value>` | — | `plu.npc.admin` | Set NPC click action |
| `/npc rename <id> <name>` | — | `plu.npc.admin` | Rename NPC |
| `/npc skin <id> <player>` | — | `plu.npc.admin` | Set skin (Citizens) |
| `/cmdsign add <command...>` | `/commandsign` | `plu.cmdsign.admin` | Create a command sign while looking at a sign |
| `/cmdsign remove` / `info` / `list` | `/commandsign` | `plu.cmdsign.admin` | Command sign management |
| `/cmdsign perm <node\|none>` | `/commandsign` | `plu.cmdsign.admin` | Set command sign permission |
| `/menu reload` / `create <id> [size]` / `delete <id>` | — | `plu.menu.admin` | Menu maintenance |
| `/menu open <id> [player]` | — | `plu.menu.admin` | Open a menu for a player |
| `/menu item <id> [player]` | — | `plu.menu.admin` | Give a menu's bound NBT item |
| `/menu help` | — | `plu.menu` | Menu command help |
| `/shortcut reload` | — | `plu.shortcut.admin` | Reload shortcut config |
| `/nick <player> <nickname>` / `nick reset <player>` | — | `plu.nick.others` | Manage other players' nicknames |

</details>

### Duration Format

`/tempban`, `/redeem` and Web APIs share the format `number + unit`:

| Suffix | Unit | Example |
|--------|------|---------|
| `s` | seconds | `30s` |
| `m` | minutes | `15m` |
| `h` | hours | `2h` |
| `d` | days | `7d` |
| `w` | weeks | `1w` |

`0` or empty = permanent.

### Common Examples

```text
# Economy and market
/pay Steve 100
/market sell 500            # list the held item for 500
/claim create 8             # 17x17 claim centered on you

# Redeem codes: 500 currency, first 50 players, valid 30 days
/redeem create WELCOME2026 500 50 30d
/redeem create # 100 1 7d   # random one-time code

# Security
/tempban Steve 1d Using cheats
/ipban BadGuy Spamming
/whitelist add Alex
/whitelist on

# Audit
/chatlog 30
/seen Steve

# Nicknames and recharge
/nick Alex
/nick reset
/charge

# Menus / NPC / signs
/menu main
/npc create Shopkeeper player
/npc action 3f8a2c1d menu shop
/cmdsign add console:say Welcome {player} to the server
/cmdsign perm plu.cmdsign.use
```

### Permission Nodes

<details>
<summary>Expand full permission table</summary>

| Permission | Default | Purpose |
|------------|---------|---------|
| `plu.home` `plu.sethome` `plu.delhome` `plu.homes` | Everyone | Homes |
| `plu.tpa` `plu.back` `plu.kit` `plu.spawn` `plu.warp` | Everyone | Basic player features |
| `plu.home.limit.<name>` | — | Home limit (works with `home.limits`) |
| `plu.money` `plu.pay` `plu.baltop` | Everyone | Economy |
| `plu.money.others` | OP | View other players' balances |
| `plu.market` | Everyone | Player market |
| `plu.market.admin` | OP | Delete any listing |
| `plu.claim` | Everyone | Land claims |
| `plu.claim.bypass` | OP | Bypass claim protection |
| `plu.claim.admin` | OP | Delete any claim |
| `plu.rules` `plu.news` | Everyone | Announcements and rules |
| `plu.redeem` | Everyone | Redeem codes |
| `plu.redeem.admin` | OP | Manage redeem codes |
| `plu.group` | Everyone | View permission groups |
| `plu.group.admin` | OP | Create / delete / edit permissions / assign players |
| `plu.login.bypass` | OP | Skip login requirement |
| `plu.setspawn` `plu.setwarp` `plu.delwarp` | OP | Maintenance |
| `plu.fly` `plu.gamemode` `plu.heal` `plu.feed` `plu.god` `plu.vanish` `plu.speed` `plu.clear` | OP | Player state |
| `plu.invsee` `plu.enderchest` | OP | Inventory viewing |
| `plu.ban` `plu.ipban` `plu.whitelist` | OP | Security controls |
| `plu.chatlog` `plu.seen` | OP | Audit and stats |
| `plu.sudo` `plu.healall` `plu.feedall` | OP | Forced and group actions |
| `plu.broadcast` `plu.reload` | OP | Messaging and maintenance |
| `plu.nick` | Everyone | Set your own nickname |
| `plu.nick.others` | OP | Set other players' nicknames |
| `plu.nick.color` | OP | Use color codes in nicknames |
| `plu.menu` | Everyone | Open custom menus |
| `plu.menu.admin` | OP | Create / delete / reload menus |
| `plu.shortcut` | Everyone | Use shortcuts (default permission when a shortcut has no `permission`) and `/shortcut` list |
| `plu.shortcut.admin` | OP | `/shortcut reload` |
| `plu.charge` | Everyone | Get a recharge bind code |
| `plu.pay.admin` | OP | Recharge packages and orders (Web panel) |
| `plu.npc.admin` | OP | NPC create / delete / actions / skins |
| `plu.cmdsign.admin` | OP | Command sign management |
| `plu.cmdsign.use` | Everyone | Example common permission for command signs |

</details>

---

## Web Admin Panel

The plugin embeds `com.sun.net.httpserver.HttpServer`; the frontend is a Vue 3 + Element Plus build distributed inside the jar.

| Item | Description |
|------|-------------|
| Default URL | `http://<server-ip>:8080/` |
| Login | Password login, returns a Bearer token |
| Token lifetime | `web.token-expiry` minutes (default 60) |
| Frontend source | `web/` resources inside the jar; `web.external-web-dir` can point to an external directory for hot updates |

**Pages**: Dashboard, Players, Console, Plugins, Worlds, Economy, Player Market, Claim Management, Redeem Codes, Recharge Management, Nicknames, Custom Menus, Shortcuts, NPC Management, Command Signs, Announcements & Rules, Accounts, Ban Management, IP Bans, Whitelist, Chat Log, Warp Management, Scheduled Tasks, Server Control.

---

## REST API

All endpoints return UTF-8 JSON. Except for login, requests must include:

```http
Authorization: Bearer <token>
```

Errors are always `{ "error": "description" }` with status codes `400` bad request / `401` unauthorized / `404` not found / `503` dependency unavailable.

<details open>
<summary><b>Authentication & Dashboard</b></summary>

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/login` | `{"password":"..."}` -> `{"token":"..."}`; 401 on failure |
| POST | `/api/logout` | Revoke token |
| GET | `/api/dashboard` | TPS, memory, online players, `vaultEnabled` / `vaultInstalled` / `luckpermsEnabled` |

</details>

<details>
<summary><b>Players / Console / Plugins / Worlds</b></summary>

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/players` | Online player list (health, gamemode, IP, ping, balance) |
| POST | `/api/players/{name}/{action}` | `kick` `heal` `feed` `kill` `god` `fly` `clear` `gamemode` `message` `teleport` `inventory` `ban` |
| GET | `/api/console?lines=200` | Console log |
| POST | `/api/console` | `{"command":"..."}` |
| GET | `/api/plugins` | Plugin list |
| POST | `/api/plugins/{name}/{action}` | `enable` `disable` `reload` |
| GET | `/api/worlds` | World list (time, weather, difficulty, seed) |
| POST | `/api/worlds/{name}/{action}` | `time` `day` `night` `weather` `difficulty` |

</details>

<details>
<summary><b>Economy / Permissions / Homes / Market / Claims</b></summary>

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/economy/{player}` | Balance and currency name (built-in economy) |
| POST | `/api/economy/{player}/{set\|add\|remove}` | `{"amount":100}` |
| GET | `/api/permissions/{player}` | Primary group and group list (built-in groups) |
| GET | `/api/homes/{player}` | Home list and limit |
| GET | `/api/market` | Listing list |
| DELETE | `/api/market/{id}` | Delete listing |
| GET | `/api/claims` | Claim list (bounds, area) |
| DELETE | `/api/claims/{id}` | Delete claim |

</details>

<details>
<summary><b>Announcements / Accounts / Redeem</b></summary>

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/announcements` | Announcement and rule content |
| POST | `/api/announcements/{news\|rules}` | `{"pages":["Page one","Page two"]}` |
| GET | `/api/accounts` | Registered accounts and login status |
| GET | `/api/redeem` | Redeem code list |
| POST | `/api/redeem` | `{"code":"WELCOME","amount":500,"maxUses":50,"duration":"30d"}` |
| POST | `/api/redeem/{code}/toggle` | Enable / disable |
| DELETE | `/api/redeem/{code}` | Delete |

</details>

<details>
<summary><b>Recharge / Nicknames / Menus / NPC / Signs</b></summary>

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/pay` | Recharge status, packages, latest orders |
| POST PUT DELETE | `/api/pay/packages`, `/api/pay/packages/{id}` | Package maintenance |
| POST | `/api/pay/orders/{no}/confirm` | Manual delivery confirmation |
| GET POST | `/api/nicknames` | Nickname list / set `{"name":"player","nick":"nickname"}` |
| DELETE | `/api/nicknames/{uuid}` | Clear nickname |
| GET POST PUT DELETE | `/api/menus`, `/api/menus/{id}` | Menu maintenance (including `items` array and `bind` config) |
| GET POST PUT DELETE | `/api/shortcuts`, `/api/shortcuts/{name}` | Shortcut maintenance (aliases, permission, cooldown, command list) |
| GET POST DELETE | `/api/npcs`, `/api/npcs/{id}` | NPC list / create / update / delete |
| GET POST DELETE | `/api/signs`, `/api/signs/{world}/{x}/{y}/{z}` | Command sign maintenance |

</details>

<details>
<summary><b>Bans / Whitelist / Audit / Warps / Tasks / Server</b></summary>

| Method | Path | Description |
|--------|------|-------------|
| GET POST DELETE | `/api/bans`, `/api/bans/{uuid}` | UUID bans |
| GET POST DELETE | `/api/ipbans`, `/api/ipbans/{ip}` | IP bans |
| GET POST DELETE | `/api/whitelist`, `/api/whitelist/{uuidOrName}` | Whitelist (path accepts name or UUID) |
| GET | `/api/chat?limit=50&player=Steve` | Chat log |
| GET | `/api/stats/{player}` | Player stats |
| GET POST DELETE | `/api/warps`, `/api/warps/{name}` | Warps |
| GET POST PUT DELETE | `/api/tasks`, `/api/tasks/{id}` | Scheduled tasks (Cron) |
| POST | `/api/tasks/{id}/run` | Run immediately |
| POST | `/api/broadcast` | `{"message":"..."}` |
| POST | `/api/server/stop` | `{"delay":5}` |
| POST | `/api/server/reload` | `Bukkit.reload()` |

</details>

---

## Data Storage

Selected by `database.enabled` and `database.type`; the codebase is transparent to all backends:

| Backend | `type` | Location / Notes |
|---------|--------|------------------|
| YAML | — (`enabled: false`) | `plugins/PluEssentials/*.yml` (split by module, default) |
| MySQL | `mysql` | `plu_*` tables, created automatically on startup, configurable prefix, bundled MySQL driver |
| PostgreSQL | `postgresql` | `plu_*` tables, created automatically on startup; UPSERTs are rewritten to `ON CONFLICT` |
| SQLite | `sqlite` | Local file `plugins/PluEssentials/pluessentials.db` (customizable via `sqlite-file`) |
| MongoDB | `mongodb` | One collection per table (default prefix `plu_`); document `_id` is derived from the primary key, auto-increment IDs use a counters collection |
| Redis | `redis` | One Hash per table (key = table name, field = primary key, value = JSON row); auto-increment IDs use `INCR`; supports `redis://` / `rediss://` (TLS) URIs |

**Connection examples**

```yaml
database:
  enabled: true
  # PostgreSQL
  type: "postgresql"
  host: "localhost"
  port: 5432            # or 0 for the default port
  database: "pluessentials"
  username: "postgres"
  password: "your-password"
  # MongoDB: type: "mongodb", port: 27017, database: "pluessentials"
  # Redis:   type: "redis", port: 6379, redis-database: 0, password in the password field
  # SQLite:  type: "sqlite", sqlite-file: "pluessentials.db"
  # Or use uri for a full connection URL (e.g. jdbc:postgresql://, mongodb://, redis://)
```

> If the connection fails or `type` is unsupported, the plugin logs an error and falls back to YAML file storage instead of blocking server startup.  
> `menus.yml`, `shortcuts.yml`, `announcements.yml` and `pay-packages.yml` remain local YAML files regardless of backend; **switching backends never migrates data automatically**.  
> The plugin bundles the PostgreSQL, SQLite and MongoDB drivers (Redis uses a built-in lightweight RESP client), bringing the jar size to ~22 MB.

<details>
<summary>Expand table schemas</summary>

| Table | Columns | Description |
|-------|---------|-------------|
| `plu_bans` | uuid, name, reason, banner, created, expires | UUID bans |
| `plu_ipbans` | ip, reason, banner, created, expires | IP bans |
| `plu_whitelist` | uuid, name | Whitelist |
| `plu_homes` | uuid, name, world, x, y, z, yaw, pitch | Homes (composite PK) |
| `plu_warps` | name, world, x, y, z, yaw, pitch | Warps |
| `plu_tasks` | id, name, command, cron, enabled, last_run | Scheduled tasks |
| `plu_chatlog` | id, time, name, uuid, world, message | Chat log |
| `plu_playerstats` | uuid, name, first_join, last_seen, playtime | Player stats |
| `plu_market` | id, seller, seller_name, item, price, created | Market listings (item Base64) |
| `plu_claims` | id, owner, owner_name, world, min_x, min_z, max_x, max_z, created | Land claims |
| `plu_accounts` | uuid, name, salt, hash, registered | Login accounts (salted hash) |
| `plu_redeem_codes` | code, amount, max_uses, used_count, expires, created, creator, enabled | Redeem codes |
| `plu_redeem_uses` | code, uuid, used_at | Redemption records (duplicate guard) |
| `plu_balances` | uuid, name, balance, updated | Built-in economy balances |
| `plu_groups` | name, prefix, weight, permissions, parent | Group definitions (comma-separated permissions, parent group) |
| `plu_player_groups` | uuid, group_name | Player-group associations |
| `plu_pay_orders` | no, uuid, player, package_id, amount_fen, coins, status, created, paid_at, openid, prepay_id, transaction_id | Recharge orders |
| `plu_nicknames` | uuid, name, nick, updated | Chinese nicknames |
| `plu_npcs` | id, name, type, world, x, y, z, yaw, pitch, action_type, action_value, skin, citizens, citizens_id, entity_uuid | NPCs |
| `plu_signs` | world, x, y, z, command, permission, creator, created | Command signs |

</details>

---

## Building from Source

### Requirements

- JDK 25 (required to compile against the MC 26.1 API; bytecode target remains Java 21)
- Maven 3.9+
- Node.js 20+ (frontend build only)

### Steps

```bash
# 1. Build the frontend
cd web-frontend
npm install
npm run build

# 2. Copy frontend output into plugin resources (Windows PowerShell)
Remove-Item -Recurse -Force src/main/resources/web
Copy-Item -Recurse web-frontend/dist src/main/resources/web

# 3. Build the plugin
cd ..
mvn clean package
```

Artifact: `target/PluEssentials-3.3.6.jar`

> Backend compilation uses `-Xlint:all,-classfile` and builds with zero warnings.
> The MySQL driver and Vue assets are shaded into the jar by `maven-shade-plugin`, resulting in ~5.3 MB.
> Compiling the MC 26.1 API requires JDK 25 (`spigot-api:26.1.2-R0.1-SNAPSHOT`); bytecode target remains Java 21.

## Project Structure

```text
plu/
├── pom.xml                     # Maven config (shades MySQL driver)
├── src/main/
│   ├── java/com/plu/plugin/
│   │   ├── Main.java           # Main class: lifecycle, command registration, manager wiring
│   │   ├── commands/
│   │   │   ├── user/           # Player commands
│   │   │   └── admin/          # Admin commands
│   │   ├── gui/                # Market GUI, book UI
│   │   ├── listeners/          # Login checks, chat audit, claim protection, market interaction
│   │   ├── managers/           # Business managers (MySQL / YAML dual backend)
│   │   ├── pay/                # WeChat Pay APIv3 client (JSAPI / callback verify & decrypt)
│   │   ├── storage/            # Multi-backend storage: MySQL / PostgreSQL / SQLite / MongoDB / Redis + auto tables
│   │   ├── util/               # Player resolution, value conversion, i18n (Lang)
│   │   └── web/                # HttpServer, router, auth, public recharge page and callback
│   └── resources/
│       ├── plugin.yml          # Command and permission declarations
│       ├── config.yml          # Default configuration
│       ├── lang/en_us.txt      # English translation dictionary
│       ├── pay/index.html      # Player recharge page (Chinese)
│       ├── pay/index-en.html   # Player recharge page (English)
│       └── web/                # Frontend build output (packed into the jar)
└── web-frontend/               # Vue 3 + Vite + Element Plus source
```

### Architecture Notes

- **No external web framework**: only the JDK's built-in `HttpServer`, shipped in a single jar; operations that modify Bukkit state from request threads return to the main thread via `Bukkit.getScheduler().runTask`.
- **Multiple storage backends**: managers share the constructor signature `XxxManager(Main plugin, DatabaseManager db)` and branch on `db.isEnabled()`. SQL backends (MySQL / PostgreSQL / SQLite) auto-create tables and rewrite dialect differences (UPSERT / INSERT IGNORE / generated IDs); MongoDB and Redis emulate the SQL subset required by the plugin through a row-store layer, so the 18 managers need no backend-specific branches.
- **No hard dependencies**: Citizens is only used via reflection to create player-skin NPCs when present; otherwise built-in entities are used. WeChat Pay uses only the JDK's `HttpClient` and JCA.
- **Hot-swappable frontend**: set `web.external-web-dir` to an external directory to bypass the jar's embedded assets.
- **Public payment isolated from admin panel**: `/pay`, `/api/pay/public/*` and `/api/pay/notify` are handled before the authenticated routes; admin tokens never participate in payment callbacks.

---

## FAQ

<details>
<summary><b>Economy says it is disabled</b></summary>

Check that `economy.enabled` is `true` in `config.yml`, then run `/plureload`. When disabled, the market, redeem codes, and leaderboard are disabled too.
</details>

<details>
<summary><b>Market cannot open and says economy is disabled</b></summary>

Same as above: the market relies on the built-in economy for charging and settlement; make sure `economy.enabled: true`.
</details>

<details>
<summary><b><code>/baltop</code> is empty or incomplete</b></summary>

The leaderboard only counts players with **balance > 0** and caches for 5 minutes. After adjusting balances, wait for the cache to expire or run `/plureload` to refresh; on large servers the first calculation may take a moment.
</details>

<details>
<summary><b>Seller did not receive money after a market sale</b></summary>

Funds are written directly to the built-in economy (even if the seller is offline); first check the balance on the "Economy" page. If `market.tax-percent` is set, the seller receives price minus tax, and the tax is destroyed as a money sink.
</details>

<details>
<summary><b>Redeem code says you have already redeemed it</b></summary>

A player can redeem each code only once; this anti-abuse rule is independent of the total uses limit. Create a new redeem code when the same player should receive currency again.
</details>

<details>
<summary><b>Balance is 0 after upgrading from Vault economy</b></summary>

Old balances live in the previous economy plugin and are not read automatically. Use the "Economy" page to `set` targets by player name, or record old values with `/money` and migrate manually.
</details>

<details>
<summary><b>Changed groups but players still have old permissions</b></summary>

Online players are reapplied immediately; offline players receive changes on next login. If LuckPerms is also installed, avoid configuring the same node in both places.
</details>

<details>
<summary><b>Claim creation fails with overlap message</b></summary>

Claims are 2D rectangles (height is unlimited); overlapping an existing claim fails. Move elsewhere or delete an existing claim first.
</details>

<details>
<summary><b>Player is still movement-restricted after joining</b></summary>

Make sure the player has run `/register` or `/login`; `login.enabled: false` disables the login requirement entirely, and `plu.login.bypass` skips it.
</details>

<details>
<summary><b>Recharge page keeps showing "Mock payment mode"</b></summary>

That means `wechatpay.mock: true`; set it to `false`. If orders fail to create afterwards, merchant credentials are incomplete: check `enabled`, `app-id`, `app-secret`, `mch-id`, `cert-serial-no`, `api-v3-key` (must be 32 chars), `notify-url`, and `private-key-path`, and ensure the private key is PKCS#8 PEM. Recharge stays unavailable when credentials are incomplete (never falls back to mock payment), and the console logs the exact reason; run `/plureload` after fixing.
</details>

<details>
<summary><b>WeChat Pay fails to launch / recharge page unreachable</b></summary>

JSAPI Pay can only be opened inside WeChat. Make sure `public-base-url` is a publicly reachable HTTPS domain configured as both the Official Account OAuth domain and the JSAPI Pay authorization directory; `notify-url` must be reachable by WeChat callbacks.
</details>

<details>
<summary><b>Player paid but did not receive currency</b></summary>

Check the order status in the Web panel "Recharge" page: a `PENDING` order can be completed with "Confirm payment". If it stays `PENDING`, check whether WeChat callbacks arrive (`notify-url`, HTTPS, firewall) and look for signature or amount mismatch messages in the log.
</details>

<details>
<summary><b>Cannot join the server after setting a Chinese game name</b></summary>

The vanilla client only allows `a-z0-9_` usernames. The plugin cannot bypass that client limitation; use a modified client or a proxy supporting Chinese IDs. If you only need Chinese display, use `/nick` ([Chinese Nicknames & Chinese IDs](#chinese-nicknames--chinese-ids)).
</details>

<details>
<summary><b>Nickname set but chat is unchanged</b></summary>

This plugin sets `displayName` and the TAB name; if another chat format plugin takes over `AsyncPlayerChatEvent` and hardcodes the real name, update its format to use the display name or `{nick}`. TAB refreshes every 5 seconds.
</details>

<details>
<summary><b>NPC has no player skin / cannot create player type</b></summary>

Player-skin NPCs require Citizens (`player` type uses Citizens automatically when present). Without Citizens it falls back to a villager and logs a console notice.
</details>

<details>
<summary><b>Right-clicking a command sign does nothing</b></summary>

Make sure the sign was created with `/cmdsign add` (visible in the Web panel list); if a permission node is set, the player needs it; `/cmdsign remove` and `perm` both require looking at the target sign first.
</details>

<details>
<summary><b>Menu-bound short command /shop does nothing or says unknown command</b></summary>

Make sure the menu configures `bind.command` and has been saved / reloaded; the console should log `Menu bind command /shop -> menu-id`. If it conflicts with an existing command (e.g. `spawn` or `menu` is taken), choose another name; command names only allow lowercase letters, digits, `_`, `-`, max 32 chars; players need `plu.menu`.
</details>

<details>
<summary><b>Right-clicking a bound item does not open the menu</b></summary>

Make sure the item material matches `bind.item.material` and contains every tag listed in `bind.item.nbt` (keys default to the `pluessentials` namespace; use `namespace:key` to match other plugins); does not trigger while sneaking; test with `/menu item <menu-id>` to get the plugin-generated bound item.
</details>

<details>
<summary><b>Config changes do not take effect</b></summary>

Run `/plureload`, or reload the plugin from the Web panel "Server Control" page.
</details>

<details>
<summary><b>Old data lost after switching to MySQL</b></summary>

The two backends do not migrate automatically; back up YAML and import manually before switching.
</details>

<details>
<summary><b>Fails to load on 1.21.2 or older (<code>NoSuchFieldError: MAX_HEALTH</code>)</b></summary>

3.1.0 is compiled against the MC 26.1 API and uses `Attribute.MAX_HEALTH` from 1.21.3, so the minimum supported version is **1.21.3**. Use the 3.0.0 jar for 1.21.2 and older (available in Releases).
</details>

<details>
<summary><b>26.1 server exits immediately / reports unsupported Java version</b></summary>

Minecraft 26.1 servers require **Java 25** (`class file version 69`). Starting with Java 21 fails immediately; switch to JDK 25. The plugin itself targets Java 21 bytecode, so no separate JDK is needed for the plugin.
</details>

---

## Version History

| Version | Highlights |
|---------|------------|
| **3.3.6** | Removed the VIP example concept: sample groups, permission nodes and kit names in the default `config.yml` and both READMEs are now `member` / `staff` / `premium`, so nothing implies built-in VIP privileges; no functional or data-format changes |
| **3.3.5** | Limits and auditing: adds a `market-listings` limit enforced by `/market` and editable from the Market page; the Groups page gains a "Limits" column and one-click "Grant plu.*"; adds **per-player limit overrides** (they beat group limits, edited per player on the Players page, stored in `player-limits.<uuid>` / the new `plu_player_limits` table); adds an **audit log** (`audit.log`, the new Audit log page and `GET /api/audit`) covering group create / update / delete, permission and member changes, and group / player limit edits; also adds `/group limit` for in-game limit management, limit source labels in the player dialog, and audit filters plus one-click clear (`POST /api/audit`) |
| **3.3.4** | Permission node improvements: `plugin.yml` now registers the `plu.*` wildcard (`children: {'*': true}`) so one node grants all PluEssentials permissions; `/group perms <group>` lists direct nodes and nodes inherited from each parent; permission nodes are validated (optional `-`, charset `a-z A-Z 0-9 _ - . *`, dot placement, max 100) and invalid ones are rejected; unregistered nodes are saved with a warning instead of being blocked, in both commands and the Web API; adds per-group numeric limits (home count, claim count, claim radius, nickname length) editable from the Players / Claims / Nicknames pages via "Group limits", resolved by weight and inheritance and taking precedence over the legacy permission nodes, and `/group check` now prints the effective limits |
| **3.3.3** | Permission-group fixes: `extractJsonField` now restores JSON string escapes (`\uXXXX`, `\"`, `\\`, etc.) and skips field names that appear inside values, fixing colored prefixes / non-ASCII text being stored as `\u0026...` literals; YAML group saving builds a complete snapshot before writing and is synchronized, so periodic `flush` cannot read a half-rebuilt file; a failed storage read keeps previously loaded groups in memory (online permissions are no longer cleared) and a broken `groups.yml` no longer throws; `none` / `-` are reserved and cannot be used as group names, while `/group create ... none` means "no parent"; `PUT /api/groups/{name}` validates the parent before writing prefix / weight, so an invalid parent no longer partially applies; adding a member by UUID requires the player to exist, preventing phantom members |
| 3.3.2 | Completed built-in permission groups: added a `parent` column to `plu_groups` with multi-level inheritance and cycle detection (older databases get an automatic `ALTER TABLE` on startup); permission resolution now goes by descending weight with the child overriding its parent inside a group, so higher-weight groups and children override lower-weight / parent nodes; `/group` gains `members` and `parent` sub-commands, `create` accepts a fourth parent argument, and sub-commands / group names / players / permission nodes all support tab completion; an empty group prefix falls back to the parent prefix; permission and inheritance changes as well as `/plureload` immediately reapply attachments to online players, fixing off-main-thread attachment writes from the web panel; added `chat.enabled` / `chat.format` (disabled by default, supports `{prefix}`, `{group}`, `{name}`, `{nick}`, `{display_name}`, `{message}`); Web API returns parents / children and adds `GET /api/groups/{name}/players`, with parent editing, member view / removal and permission search in the panel; fixed `extractJsonField` parsing of empty strings |
| 3.3.1 | Expanded storage backends: `database.type` supports `mysql` / `postgresql` / `sqlite` / `mongodb` / `redis` (YAML remains default), bundling PostgreSQL / SQLite / MongoDB drivers and a lightweight Redis RESP client; SQL backends auto-create tables and adapt UPSERT / `INSERT OR IGNORE` / `ON CONFLICT` / generated IDs; MongoDB collection row store and Redis Hash row store; automatic fallback to YAML on connection failure; added a startup banner on load (colored console output + `latest.log`, localized); fixed SQLite BIGINT cast errors, `/plureload` not reloading the database connection, and stale backend state when disabled or misconfigured; updated Chinese / English README and `config.yml` |
| 3.3.0 | Added Chinese / English bilingual support: new `language: zh\|en` in `config.yml` (default `zh`), live switching via `/plureload`; built-in English dictionary (915 entries, preserving `&` / `§` color codes) and `Lang` translator; all in-game command feedback, help, errors, kick / ban / whitelist messages, default menus, menu and player market GUIs, command signs, announcement / rule books, TAB, and recharge credit messages in English; Web Admin Panel translates embedded JS / HTML per language and switches the Element Plus locale via `window.__PLU_LANG__`; `/pay` player recharge page provides a full English version, public recharge API errors, package names and currency are translated; `/api/*` error JSON translated; README language configuration docs added |
| 3.2.0 | Custom menu improvements: menu items support `nbt` tags and `give` on click; menus can bind short commands (`bind.command` / `bind.aliases`, dynamically registering `/shop` etc.) or items with NBT tags (`bind.item`, right-click to open); added `/menu item <id> [player]`; added global custom shortcuts (`shortcuts.yml`, `/shortcut`, `/shortcut reload`, with aliases, permissions, cooldowns, placeholders and loop protection); Web panel "Shortcuts" page; expanded placeholder variables (`{world}`, `{x}`/`{y}`/`{z}`, `{health}`, `{level}`, `{gamemode}`, `{ping}`, `{balance_raw}`, `{group}`, `{prefix}`, `{date}`, `{datetime}` etc. shared by menus / shortcuts / NPC / signs / TAB); menu permission, open / click sounds, separate left / right-click commands, enchantment glint, CustomModelData, player skull skin, left/right-click-only handling, `/menu help` and `/menu open` |
| 3.1.1 | Bug fixes: mock recharge no longer downgrades automatically when credentials are missing (controlled only by `wechatpay.mock`), private key cache refreshed on reload; NPC `console` action works, right-click cancels vanilla interaction; Web API main-thread dispatch and concurrency safety (player actions / economy / bans / warps / database / managers); fixed `/plureload` not refreshing nicknames, nickname TAB truncation, login command prefix matching, cron validation and `*/n` calculation, Web external directory path traversal, etc.; added menu ID and task cron validation, economy amount validation |
| 3.1.0 | Minecraft **26.1** support: upgraded to `spigot-api 26.1.2`, adapted `Attribute.MAX_HEALTH`, tested on Paper 26.1.2 and Paper 1.21.3 |
| 3.0.0 | WeChat Pay APIv3 JSAPI recharge, Chinese nicknames and Chinese ID compatibility, custom menus, NPCs (built-in + Citizens), command signs; 5 new Web panel pages; README completed with all commands and permission nodes |
| 2.1.0 | Removed Vault / economy plugin / LuckPerms dependencies in favor of built-in economy and permission groups; added `/group` and the Web groups page |
| 2.0.0 | First public release (MIT license) |

## Author

<table>
<tr><td><b>Author</b></td><td>stonestsy</td></tr>
<tr><td><b>Developer</b></td><td>stonestsy</td></tr>
<tr><td><b>Repository Maintainer</b></td><td>stonestsy</td></tr>
</table>

Issues and Pull Requests are welcome. When reporting a problem, please include: server type and version, Java version, plugin version, and the full stack trace.

## License

This project is open source under the [MIT License](LICENSE), Copyright (c) 2026 stonestsy.

You are free to use, modify, distribute, and use it commercially, provided the original copyright notice and license notice are retained.

---

<div align="center">
<sub>Built with Java 21 · Bukkit API 26.1 · Vue 3</sub>
</div>

