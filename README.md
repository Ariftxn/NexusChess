# NexusChess Android v0.2.0

Aplikasi Android Kotlin (Jetpack Compose) yang mem-porting engine `nexus-chess` v0.2.0 secara penuh ke Kotlin murni dengan antarmuka papan analisis multi-panah.

## Fitur
- **Port 1:1 Engine `nexus-chess-v0.2.0`:** `Move`, `Board` (FEN, castling, en passant, promosi, perft, SAN), `TranspositionTable`, `Evaluation`, `Ordering`, `Quiescence`, dan `Searcher` (Negamax + Alpha-Beta + Iterative Deepening + pembatalan kooperatif).
- **Panah Multi-PV dengan Persentase:** Menampilkan hingga 3 kandidat langkah terbaik (biru `#1`, kuning `#2`, merah `#3`) lengkap dengan badge `%` bobot softmax dari skor engine.
- **Mode Analisis & Lawan Nexus:** Step maju/mundur, putar papan, promosi pion, slider depth 1–5.
- **Import Arsip Publik Chess.com (Read-Only):** Cukup masukkan username publik untuk memuat game yang **sudah selesai** (tanpa login, password, atau overlay live).
- **Import FEN / PGN Manual.**

## Build APK via GitHub Actions
Push repositori ini ke GitHub dan push tag `v0.2.0` untuk menghasilkan `NexusChess-debug.apk`.
