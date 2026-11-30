package id.mizzxproject.prime.shizuku;

interface IShellService {
    // Kode transaksi 16777114 = destroy(), dipakai Shizuku UserService.
    void destroy() = 16777114;

    // Hanya perintah di allowlist ShellService yang dijalankan; selain itu mengembalikan string kosong.
    String exec(String command) = 1;
}
