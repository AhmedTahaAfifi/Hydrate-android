# Local-first, no backend, no accounts

All data lives on the device; durability comes from Android's built-in backup (Auto Backup / device-to-device transfer), not from a server. We rejected an account + cloud sync backend because, for a single-user water tracker, it would roughly double the system (auth, API, hosting, privacy obligations) for the one benefit of cross-device sync. Consequence: the app needs no INTERNET permission and no account flow; adding sync later means introducing a backend and a conflict model, not flipping a switch.
