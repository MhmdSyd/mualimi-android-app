# Backup and restore

## When
After data changes (about 15 s later), on app start, and manually. WorkManager queues the work,
waits for network and retries with exponential backoff (up to 8 retries). Until Drive is connected
nothing is uploaded; the local database is always the working copy.

## Consistency
Writes and snapshots share one lock per teacher. A snapshot copies the database **and its WAL**,
merges them in the copy, and runs `integrity_check` before upload.

## Publishing
Upload as `.tmp`, compare MD5, confirm the cloud revision is unchanged, rename to `.bin`.
Each file has `revision`, `version` and `schema` properties; Drive supplies the timestamp.
The newest two published versions are kept.

## Conflicts (single writer)
| Cloud | This device | Result |
|---|---|---|
| none | has data | upload |
| revision it last wrote or restored | changed | upload |
| unknown revision | no teaching data | offer restore |
| unknown revision | has data | **conflict**: nothing uploaded until the teacher picks restore or keep this device |

There is no merging. Drive has no compare-and-swap, so two devices publishing within the same moment
can both succeed; the next sync on the losing device reports a conflict, and its data stays on it.

## Encryption and recovery
- Backup: gzip then AES-256-GCM, bound to the teacher id.
- The random 256-bit key is stored on the device wrapped by an Android Keystore key.
- To restore on another device the teacher needs the **recovery code** (the key itself, shown in
  Settings). **If the device is lost and the code was not saved, the backup cannot be decrypted.**
  This is the price of Google (or anyone with Drive access) being unable to read it.
- New phone: sign in, complete the profile, connect Drive, enter the code, restore.
  The restored profile replaces the one just typed.
- Access tokens are never stored; all traffic is HTTPS.

## Limits
- The local database is protected by the Android app sandbox and device encryption, not by SQLCipher.
- The backup is processed in memory, which suits a single teacher's data volume.
- Sync status other than pending / last backup time is not persisted across app restarts.
