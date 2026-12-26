# Workshift

App jadual shift Group C (pusingan 13 hari, Jun 2026 hingga Disember 2027), dengan OT harian dan anggaran gaji bulanan.

Semua kod ada dalam `index.html`. Buka fail itu dalam browser untuk guna app.

- Dalam Claude, data disimpan dalam simpanan peribadi akaun yang membukanya.
- Di luar Claude, data disimpan dalam browser telefon itu sahaja, dan hilang kalau data browser dipadam.

Bayaran OT = jam OT x gaji sejam x kadar. Kadar disimpan ikut bulan mula, jadi kadar baru tidak mengubah bulan sebelumnya.

## App Android

Folder `android/` membungkus `index.html` sebagai app yang jalan tanpa internet. `android/build.sh` membina APK. Kunci tandatangan tidak disimpan dalam repo ini, dan kunci yang sama mesti dipakai untuk setiap versi baru supaya telefon boleh update tanpa buang data. Naikkan `versionCode` dalam `AndroidManifest.xml` untuk setiap versi.

Fon Figtree dan Playfair Display ikut lesen dalam `android/FONT-LICENSES.txt`.
