# CrUnicoder

Advanced Minecraft chat guard plugin for Paper/Spigot/Folia servers.

- **Version:** `2.2`
- **Author:** Croxlv
- **API Version:** `1.13+` (built with Paper API `1.20.1-R0.1-SNAPSHOT`)
- **Java:** `21`
- **Folia Supported:** Yes (`folia-supported: true`)

## Features

- **Unicode Filter** — Blocks disallowed characters and custom regex patterns (e.g. ItemsAdder private-use characters, `:emoji:` patterns).
- **Multi-Level Swear Filter (Per-Language Toggle)** — 3 severity levels (`level_1`, `level_2`, `level_3`) with independent enable/disable switches per language (`tr`, `en`, `de`, `es`, `fr`, `ru`, `ku`).
- **Anti-Advertising** — Blocks web links, IP addresses, and Discord invites with whitelist support.
- **Anti-Spam** — Flood, repeated message, and caps-lock protection.
- **Item-in-Chat Filter** — Checks held item display names when players type the trigger (default: `[item]`).
- **Auction Guard** — Prevents listing items with prohibited names in auction/market GUIs.
- **Blocked Items Guard** — Configurable blocked items via `blocked-items.yml`.
- **Additional Guards** — Anvil, crafting, blocked commands, and tab-complete protection.
- **Custom Punishment System** — Optional built-in ban, tempban, mute, tempmute, ipban, and kick commands.
- **Discord Webhook Reporting** — Sends violation embeds to a Discord channel (`discord.yml`).
- **Multi-Language Messages** — Built-in `en`, `tr`, `ru`, `de`, `es`, and `fr` language files (`lang/`).

## Commands

| Command | Aliases | Permission | Description |
| --- | --- | --- | --- |
| `/crunicoder [reload]` | `/unicoder`, `/ucreload`, `/crunicoderreload` | `crunicoder.admin` | Main admin & reload command |
| `/clearchat` | `/cc`, `/chatclear` | `crunicoder.clearchat` | Clears chat for all players |
| `/playerinfo <player>` | `/pinfo`, `/uinfo` | `crunicoder.admin` | Shows info about an online player |
| `/cban` | — | `crunicoder.ban` | Permanently ban a player |
| `/ctempban` | — | `crunicoder.tempban` | Temporarily ban a player |
| `/cunban` | — | `crunicoder.unban` | Unban a player |
| `/cmute` | — | `crunicoder.mute` | Permanently mute a player |
| `/ctempmute` | — | `crunicoder.tempmute` | Temporarily mute a player |
| `/cunmute` | — | `crunicoder.unmute` | Unmute a player |
| `/cipban` | — | `crunicoder.ipban` | Permanently IP-ban a player |
| `/cunipban` | — | `crunicoder.unipban` | Unban an IP |
| `/ckick` | — | `crunicoder.kick` | Kick a player |

## Permissions

- `crunicoder.admin` (default: `op`) — Full admin access (`reload`, `playerinfo`, bypass)
- `crunicoder.bypass` (default: `false`) — Bypass unicode, swear, and blocked-item filters
- `crunicoder.clearchat` (default: `op`)
- `crunicoder.ban`, `crunicoder.tempban`, `crunicoder.unban` (default: `op`)
- `crunicoder.mute`, `crunicoder.tempmute`, `crunicoder.unmute` (default: `op`)
- `crunicoder.ipban`, `crunicoder.unipban` (default: `op`)
- `crunicoder.kick` (default: `op`)

## Per-Language Swear Filter Configuration

In `config.yml`, toggle any language on or off (`true` = blocked, `false` = allowed). For example, disabling `tr` allows Turkish words across all three levels while keeping other languages blocked:

```yaml
swear_filter_languages:
  tr: true   # Turkish
  en: true   # English
  de: true   # German
  es: true   # Spanish
  fr: true   # French
  ru: true   # Russian
  ku: true   # Kurdish
```

After editing, run `/crunicoder reload`.

## Building from Source

Requires **Java 21** and **Maven**:

```bash
mvn clean package
```

The compiled jar will be created at:

```
target/CrUnicoder-2.2.jar
```

## Configuration Files

- `config.yml` — Main settings, swear filters, anti-spam, anti-advertising, auction guard
- `discord.yml` — Discord webhook reporting settings
- `blocked-items.yml` — Blocked item rules
- `lang/*.yml` — Player-facing messages (`en`, `tr`, `ru`, `de`, `es`, `fr`)

## Credits

- **Author:** Croxlv
- Built with assistance from **Claude** (AI).
