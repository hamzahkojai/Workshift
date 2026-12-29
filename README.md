# Workshift

App jadual shift Group 1, 2 dan 3 (pusingan 13 hari, Jun 2026 hingga Disember 2027), dengan OT harian dan anggaran gaji bulanan.

Semua kod ada dalam `index.html`. Buka fail itu dalam browser untuk guna app.

- Dalam Claude, data disimpan dalam simpanan peribadi akaun yang membukanya.
- Di luar Claude, data disimpan dalam browser telefon itu sahaja, dan hilang kalau data browser dipadam.

Bayaran OT = jam OT x gaji sejam x kadar. Kadar disimpan ikut tempoh gaji, jadi kadar baru tidak mengubah tempoh sebelumnya.

Warna app boleh ditukar di Tetapan > Warna app: tema nude atau bright, atau setiap warna sendiri. Tema disimpan bersama tetapan.

Elaun shift dikira untuk setiap shift dalam tempoh gaji (asal: 7A RM 2.50, 7P RM 8.50) dan boleh diubah dalam Tetapan.

Gaji dikira ikut tempoh gaji (contoh: November ialah 8 Nov hingga 4 Dis), bukan bulan kalendar. Tarikh tempoh yang belum diisi ialah anggaran. Gaji masuk 27hb, atau hari bekerja sebelumnya kalau 27hb jatuh pada Sabtu, Ahad atau cuti umum.

App bermula dalam English. Bahasa Melayu boleh dipilih masa mula-mula buka app, atau di Settings > Language / Bahasa. Nama shift asal ikut bahasa, dan nama yang ditulis sendiri tidak berubah.

Nama orang yang cover ditulis di bawah hari cuti dalam kalendar, dengan warna shift yang dia kerja. Nama tanpa dipotong ada di bawah kalendar.

Swap shift: tekan satu hari kerja, pilih 7A atau 7P, kemudian pilih nama kawan. App tukar satu block sekali (biasanya 2 hari), dan hanya tunjuk swap yang memberi kedua-dua orang rehat sekurang-kurangnya 8 jam.

Setiap group ada rekod sendiri (cuti, cover, swap dan OT), jadi tukar group tidak mencampurkan data. Rekod lama daripada versi sebelum 2.3 diasingkan sekali masa app dibuka, dan salinan asalnya dibiarkan.

Masuk ganti kawan: tekan hari Off atau Rehat, pilih "Cover for someone", kemudian pilih nama. Semua jam shift itu dikira OT ikut kadar hari Off atau Rehat, dan elaun shift dikira.

Department FAL atau FAG dipilih dengan butang di atas halaman Schedule. Tekan untuk tengok; "Make this my group" untuk tukar jadual sendiri. Boleh juga dipilih masa mula-mula buka app, atau dalam Settings. Kedua-duanya ikut pusingan Group 1, 2 dan 3 yang sama, tetapi senarai nama dan rekodnya berasingan.

Elaun bulanan: attendance (asal RM 150), transport (asal RM 200) dan lain-lain. Semuanya boleh diubah dalam Settings.

## Muat turun dan update

Halaman muat turun: https://hamzahkojai.github.io/Workshift/ (GitHub Pages, branch `update`). Kod halaman itu ada dalam `unduh/`.

App menyemak `versi.txt` dalam branch `update` setiap kali dibuka. Jika ada versi baru, app memuat turun halaman yang baru selepas pengguna tekan "Update now". Setiap update ditandatangani dengan kunci APK dan disemak dalam `Kemas.java` sebelum dipasang. Repo ini perlu kekal Public supaya update dan halaman muat turun berfungsi.

APK di halaman itu tiada nama pasukan. `NAMA_KUNCI` ialah senarai nama yang dikunci (PBKDF2-SHA256, AES-256-GCM) dan dibuka oleh pautan team yang dikongsi secara peribadi; pautan itu tidak disimpan di sini. Nama dikongsi melalui "Share app with friends" dalam Settings: nama berada selepas tanda `#` dalam pautan, jadi tidak dihantar ke pelayan.

## Notification cover

Bila cuti disimpan dengan nama cover, app menghantar permintaan ke Firestore projek team, terkunci dengan kunci team (AES-256-GCM). Telefon penerima menyemak lebih kurang setiap 15 minit (`Semak.java`) dan memasang peringatan sendiri (`Peringat.java`). `Siaga.java` menjaga satu sambungan terbuka ke Firestore (`Talian.java`) supaya permintaan sampai serta-merta; semakan 15 minit kekal sebagai sandaran. Telefon penerima menghantar resit, jadi penghantar nampak "Sent" atau "Received" di bawah kalendar. Alamat dan kunci saluran tidak ada dalam repo; ia sampai bersama nama pasukan dalam pautan team.

## App Android

Bila nak cuti, app tunjuk siapa boleh cover dan simpan nama yang dipilih. Orang Off masuk 7P dan orang Rehat masuk 7A. Kalau shift yang kosong itu bukan yang dia masuk, seorang dari shift lain pindah, supaya tiada shift yang kurang orang. Pada hari shift pendek (A, B, C), dua group lain masuk 7A dan 7P. Setiap orang ada rehat sekurang-kurangnya 8 jam. Nama ahli pasukan diisi dalam Tetapan. Senarai nama asal (`pasukan.js`) sengaja tidak disimpan dalam repo ini.

Folder `android/` membungkus `index.html` sebagai app yang jalan tanpa internet. `android/build.sh` membina APK. Kunci tandatangan tidak disimpan dalam repo ini, dan kunci yang sama mesti dipakai untuk setiap versi baru supaya telefon boleh update tanpa buang data. Naikkan `versionCode` dalam `AndroidManifest.xml` untuk setiap versi.

Fon Outfit ikut lesen dalam `android/FONT-LICENSES.txt`.
