# Security & Threat Model — Accountant Pro

## Implemented Controls (M1 + M2)
1. **Single-Owner Authentication:**
   - First-run setup creates one fixed `owner_primary` profile in `owner_profile`.
   - Owner PINs (6–12 digits) are salted with 16-byte `SecureRandom` and hashed using `PBKDF2WithHmacSHA256` (120,000 iterations, 256-bit key). Verification uses constant-time `MessageDigest.isEqual`.
   - Repeated failed attempts trigger temporary exponential cooldowns (30s at 5 failures, 300s at 10+ failures) persisted in DataStore.
2. **Biometric Unlock & Lifecycle Lock:**
   - Optional AndroidX `BiometricPrompt` (`BIOMETRIC_STRONG`) gated by hardware capability check.
   - `MainActivity` tracks `ON_STOP` / `ON_START` lifecycle transitions and locks the session automatically when backgrounded past the owner's configured timeout (1, 5, 15, or 30 minutes), plus instant manual locking.
3. **Keystore Metadata Sealing:**
   - `AndroidKeyStoreCipher` generates and uses an `AES/GCM/NoPadding` 256-bit key inside `AndroidKeyStore` for sealing sensitive local metadata (including sealing the active workspace ID on Android devices). When running under JVM/Robolectric tests where `AndroidKeyStore` is absent, `SecurityPreferencesStore` stores the active company UUID in app-private DataStore without weakening on-device Keystore enforcement.
4. **Backup Exclusion & Database Integrity:**
   - `android:allowBackup="false"` in `AndroidManifest.xml` prevents unencrypted OS cloud backup of local accounting SQLite files.
   - `DatabaseIntegrityChecker` executes `PRAGMA integrity_check` and `PRAGMA foreign_key_check`, logging verification outcomes to `audit_logs`.
   - `PRAGMA foreign_keys = ON`, `ON DELETE RESTRICT` on `accounting_periods` and `tax_profiles`, and non-destructive migrations (`MIGRATION_1_2`, `MIGRATION_2_3`) protect relational integrity.
5. **Multi-Company Data Isolation & Lifecycle Safety (M2):**
   - DAOs and `CompanyRepository` scope all period, tax profile, settings, and company audit queries strictly by `company_id` and validate entity ownership (`period.companyId == companyId`) before updates.
   - Archiving clears the active workspace if selected, preventing queries against archived active workspaces.
   - Permanent deletion of companies with configuration or audit records is blocked; archive/restore preserves audit continuity.

## Threat Model Summary
| Asset | Threat | M1–M2 Mitigation | Residual Risk / M10 Plan |
| :--- | :--- | :--- | :--- |
| Owner PIN | Offline brute-force / plaintext read | PBKDF2-HMAC-SHA256 (120k iters, unique salt) + attempt cooldown | Lockout relies on local DataStore; device reboot/root bypasses OS sandbox |
| Client Company Data | Cross-company mixup or accidental delete | `company_id`-scoped DAOs/repos, `ON DELETE RESTRICT`, archive-only lifecycle | Single-process local app (M10 adds SQLCipher DB encryption) |
| Local SQLite DB | Rooted device file extraction | App private storage + `allowBackup="false"` | **Not yet SQLCipher-encrypted in M1–M2** (planned M10) |
| Cloud Backups | Unencrypted DB upload | Disabled OS auto-backup (`allowBackup="false"`) | Encrypted user-initiated backup bundles planned in M10 |
| Biometric Auth | Weak biometrics spoofing | Restricted to `BIOMETRIC_STRONG` | Requires device lock screen enrollment |

## Known Limitations (M1–M2)
- **Database File Encryption:** Room currently uses standard Android SQLite without SQLCipher full-file encryption. Full SQLCipher integration with a Keystore-wrapped database key is scheduled for **Milestone M10**.
- **Encrypted Backups:** External encrypted backup/restore export is scheduled for **Milestone M10**.
- **Key Management Rule:** Backup encryption keys must never be stored alongside exported backup files.
