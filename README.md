# FloatText Studio — prototype

Android overlay prototype untuk menampilkan URL WebSource di atas aplikasi/game.

## Build APK tanpa PC
1. Buka tab Actions di repository.
2. Pilih workflow Build FloatText Studio APK.
3. Setelah selesai, unduh artifact FloatTextStudio-debug-apk.
4. Ekstrak ZIP artifact lalu instal app-debug.apk di Android.

## Catatan
- WebView 100% opacity dan background WebView transparan; transparansi isi widget bergantung pada situs penyedia.
- Panel awal berukuran tetap 560x300 dp dan dapat dipindahkan melalui bar atas.
- Izin tampil di atas aplikasi lain diperlukan. Beberapa game dapat membatasi overlay.
- Tidak meminta atau menyimpan password Sociabuzz. Gunakan URL widget/browser-source yang memang disediakan untuk ditampilkan.
- Ini masih prototype WebSource; editor teks melayang dan bubble launcher belum tersedia dan belum diuji di perangkat fisik.
