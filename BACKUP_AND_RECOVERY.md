# Backup & Recovery — Accountant Pro

## Current M1 State
- Unencrypted Android OS cloud auto-backup is intentionally **disabled** (`android:allowBackup="false"`) so sensitive financial SQLite files are never uploaded in plaintext.
- Local SQLite runs in `WRITE_AHEAD_LOGGING` mode with explicit migrations (`AccountantMigrations`) and on-demand `PRAGMA integrity_check` + `PRAGMA foreign_key_check`.

## Planned Encrypted Backup & Restore (M10)
1. **Encrypted Archive Format:** Export compressed database + document bundle encrypted with AES-256-GCM using a user passphrase (Argon2id/PBKDF2 key derivation) or recovery key never stored beside the backup file.
2. **Manifest & Checksum:** Include schema version, company count, SHA-256 integrity manifest, and creation timestamp.
3. **Clean-Install Recovery Test:** Verify end-to-end restoration on a fresh app install before M10 release sign-off.
4. **Optional Cloud Sync/Backup:** Supabase Storage/Auth may be introduced optionally only if cross-device backup is needed, protected by strict Row Level Security.
