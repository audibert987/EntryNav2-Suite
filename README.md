# EntryNav2 Suite (Unofficial)

**Free & Source-Available Android companion app for BMW / MINI EntryNav2 Head Units.**  
Install, verify, update, collect sanitized logs, or cleanly uninstall **Android Auto** (`Jiraiya43`) and **Apple CarPlay** (`oguzkarcan`) directly from your smartphone over ENET — plus a built-in read-only/interactive **SSH terminal**.

<img width="185" alt="image" src="https://github.com/user-attachments/assets/e3551839-4c76-4274-a4a7-89f9212cb370" />
<img width="185" alt="image" src="https://github.com/user-attachments/assets/eabe4708-d004-4f78-8bd9-d6cb58ba50a4" />
<img width="185" alt="image" src="https://github.com/user-attachments/assets/45c60b77-4589-42a4-8bcf-4fc0282d423c" />
<img width="185" alt="image" src="https://github.com/user-attachments/assets/2a9c20cc-869e-4ce5-a8e7-b49be2dedced" />

> **IMPORTANT — SSH PREREQUISITE (READ BEFORE DOWNLOADING)**  
> This app requires an EntryNav2 Head Unit with **SSH root access already unlocked** and a known root password.  
> - This app **does NOT unlock SSH** on your Head Unit (SSH unlocking is an external third-party procedure, typically paid).  
> - This app **does NOT include, store, or provide SSH passwords**.  
> - **100% Free:** if someone charged you for this app, ask for a refund immediately.

---

## Features

- **Bilingual UI:** English (default) & Italian selectable in-app (`EN ▾` / `IT ▾`).
- **Auto IP Discovery (`Scan IP`):** Detects the Head Unit over USB-C Ethernet or local ENET Wi-Fi (BMW ZGW/DoIP UDP + SSH probe) and remembers the last used IP.
- **Offline Release Caching:** Download official releases on home Wi-Fi and install them later in your garage without Internet access.
- **Strict SHA-256 Verification:** Verifies upstream SHA-256 checksums on download and re-verifies the cached archive before uploading to `/tmp`.
- **Safe Read-Only Testing (Step 2):** Always available to test ENET/SSH connectivity, inspect installed binaries, or run full `--compat` + `--dry-run` checks before touching internal flash.
- **Independent Clean Uninstall:** Remove Android Auto or Apple CarPlay separately (using official rollback for CarPlay) to restore stock EntryNav2 state.
- **Sanitized Diagnostic Logs:** Automatically redacts MAC addresses, BMW/MINI VINs, Apple UDIDs, private keys/tokens, and non-local IPv4 addresses before saving/sharing.
- **Interactive SSH Terminal:** Built-in shell with quick read-only diagnostic shortcuts, command history, and `^C`.

## Requirements

1. Android 8.0+ (API 26+) smartphone.
2. USB-C to Ethernet adapter + BMW **ENET cable** (or ENET Wi-Fi adapter).
3. BMW / MINI **EntryNav2** Head Unit with **SSH root access already unlocked** and your root password.

## Download

Get the latest signed APK and `SHA256SUMS.txt` from the **[Releases](https://github.com/audibert987/EntryNav2-Suite/releases)** page.

## Credits

- **Android Auto module:** [Jiraiya43 / EntryNav2-Android-Auto](https://github.com/Jiraiya43/EntryNav2-Android-Auto)
- **Apple CarPlay module:** [oguzkarcan / EntryNav2-CarPlay](https://github.com/oguzkarcan/EntryNav2-CarPlay)
- **SSH client library:** [mwiede / jsch](https://github.com/mwiede/jsch) (BSD 3-Clause — see `THIRD_PARTY_NOTICES.md`)

Published as an unofficial companion app with permission from the respective module authors.

## License & Legal Disclaimer

- **License:** [PolyForm Noncommercial License 1.0.0](LICENSE) — Free for personal, non-commercial use. Commercial use, resale, or paid redistribution is strictly prohibited.
- **Trademarks:** This is an independent, unofficial project. It is **not** affiliated with, endorsed by, or sponsored by BMW AG, MINI, Google LLC, or Apple Inc. All trademarks belong to their respective owners.
- **Use at Your Own Risk:** This tool performs `root` operations on automotive head units. Software is provided **"AS IS"** without warranty of any kind. The author assumes no liability for vehicle damage, data loss, or head unit malfunctions.


