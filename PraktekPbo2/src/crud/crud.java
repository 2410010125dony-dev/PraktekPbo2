package crud;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;

/**
 * CRUD generik: struktur tabel (kolom, primary key, foreign key, enum) dibaca
 * langsung dari database, jadi satu class ini bisa dipakai untuk semua tabel
 * di database klinik_gocare (jadwal_perawat, keluarga, obat, pemesanan,
 * rekam_medis, rm_obat).
 */
public class crud {

    private String username = "root";
    private String password = "";
    private String urlDatabase = "jdbc:mysql://localhost:3306/klinik_gocare"
            + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private Connection koneksidb;

    // Informasi satu kolom
    public static class Kolom {
        public String nama;
        public String tipe;            // int, varchar, date, enum, ...
        public boolean pk;             // bagian dari primary key
        public boolean otomatis;       // auto_increment
        public boolean bolehNull;
        public boolean wajib;          // NOT NULL, tanpa default, bukan auto_increment
        public List<String> pilihan = new ArrayList<>();   // isi ENUM
        public String fkTabel;         // tabel referensi (foreign key)
        public String fkKolom;         // kolom referensi

        public boolean numerik() {
            switch (tipe) {
                case "int": case "bigint": case "smallint": case "tinyint":
                case "mediumint": case "decimal": case "float": case "double":
                    return true;
                default:
                    return false;
            }
        }
    }

    public crud() {
        try {
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");   // Connector/J 8.x
            } catch (ClassNotFoundException ex) {
                Class.forName("com.mysql.jdbc.Driver");      // Connector/J 5.x
            }
            this.koneksidb = DriverManager.getConnection(urlDatabase, username, password);
            System.out.println("database terkoneksi");
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Koneksi gagal: " + e);
        }
    }

    // ===================== HELPER =====================
    private String q(String nama) {
        return "`" + nama.replace("`", "``") + "`";
    }

    // pemesanan_id -> "Pemesanan ID" ; tgl_bayar -> "Tgl Bayar"
    public static String label(String nama) {
        StringBuilder sb = new StringBuilder();
        for (String kata : nama.split("_")) {
            if (kata.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            if (kata.equalsIgnoreCase("id") || kata.equalsIgnoreCase("rm")) {
                sb.append(kata.toUpperCase());
            } else {
                sb.append(Character.toUpperCase(kata.charAt(0))).append(kata.substring(1));
            }
        }
        return sb.toString();
    }

    // ===================== STRUKTUR =====================
    public List<String> daftarTabel() {
        List<String> daftar = new ArrayList<>();
        if (koneksidb == null) return daftar;
        try (Statement st = koneksidb.createStatement();
             ResultSet rs = st.executeQuery("SHOW FULL TABLES WHERE Table_type = 'BASE TABLE'")) {
            while (rs.next()) {
                daftar.add(rs.getString(1));
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal mengambil daftar tabel: " + e.getMessage());
        }
        return daftar;
    }

    public List<Kolom> ambilKolom(String tabel) {
        List<Kolom> daftar = new ArrayList<>();
        if (koneksidb == null || tabel == null) return daftar;
        try {
            String sql = "SELECT COLUMN_NAME, DATA_TYPE, COLUMN_TYPE, IS_NULLABLE, COLUMN_KEY, EXTRA, COLUMN_DEFAULT "
                    + "FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? "
                    + "ORDER BY ORDINAL_POSITION";
            try (PreparedStatement ps = koneksidb.prepareStatement(sql)) {
                ps.setString(1, tabel);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Kolom k = new Kolom();
                        k.nama = rs.getString(1);
                        k.tipe = rs.getString(2).toLowerCase();
                        String tipeLengkap = rs.getString(3);
                        k.bolehNull = "YES".equalsIgnoreCase(rs.getString(4));
                        k.pk = "PRI".equalsIgnoreCase(rs.getString(5));
                        String extra = rs.getString(6);
                        k.otomatis = extra != null && extra.toLowerCase().contains("auto_increment");
                        boolean adaDefault = rs.getString(7) != null;
                        k.wajib = !k.bolehNull && !k.otomatis && !adaDefault;
                        if (k.tipe.equals("enum")) {
                            Matcher m = Pattern.compile("'((?:[^']|'')*)'").matcher(tipeLengkap);
                            while (m.find()) {
                                k.pilihan.add(m.group(1).replace("''", "'"));
                            }
                        }
                        daftar.add(k);
                    }
                }
            }

            // Foreign key
            String sqlFk = "SELECT COLUMN_NAME, REFERENCED_TABLE_NAME, REFERENCED_COLUMN_NAME "
                    + "FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = DATABASE() "
                    + "AND TABLE_NAME = ? AND REFERENCED_TABLE_NAME IS NOT NULL";
            try (PreparedStatement ps = koneksidb.prepareStatement(sqlFk)) {
                ps.setString(1, tabel);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        for (Kolom k : daftar) {
                            if (k.nama.equalsIgnoreCase(rs.getString(1))) {
                                k.fkTabel = rs.getString(2);
                                k.fkKolom = rs.getString(3);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal membaca struktur tabel: " + e.getMessage());
        }
        return daftar;
    }

    // ===================== READ =====================
    public DefaultTableModel tampilData(String tabel, List<Kolom> kolom) {
        List<String> judul = new ArrayList<>();
        for (Kolom k : kolom) judul.add(label(k.nama));
        DefaultTableModel model = new DefaultTableModel(judul.toArray(), 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        if (koneksidb == null || tabel == null) return model;

        StringBuilder sql = new StringBuilder("SELECT * FROM " + q(tabel));
        List<String> urut = new ArrayList<>();
        for (Kolom k : kolom) if (k.pk) urut.add(q(k.nama));
        if (!urut.isEmpty()) sql.append(" ORDER BY ").append(String.join(", ", urut));

        try (Statement st = koneksidb.createStatement();
             ResultSet rs = st.executeQuery(sql.toString())) {
            int n = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                Object[] baris = new Object[n];
                for (int i = 0; i < n; i++) {
                    baris[i] = rs.getString(i + 1);
                }
                model.addRow(baris);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal menampilkan data: " + e.getMessage());
        }
        return model;
    }

    // Isi pilihan untuk kolom foreign key (nilai yang ada di tabel referensi)
    public List<String> ambilNilaiKolom(String tabel, String kolom) {
        List<String> daftar = new ArrayList<>();
        if (koneksidb == null) return daftar;
        try (Statement st = koneksidb.createStatement();
             ResultSet rs = st.executeQuery("SELECT DISTINCT " + q(kolom) + " FROM " + q(tabel)
                     + " WHERE " + q(kolom) + " IS NOT NULL ORDER BY 1")) {
            while (rs.next()) {
                daftar.add(rs.getString(1));
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal mengambil pilihan dari " + tabel + ": " + e.getMessage());
        }
        return daftar;
    }

    // ID otomatis: lanjutkan pola ID terakhir (PMS002 -> PMS003, 7 -> 8)
    public String buatIdBaru(String tabel, String kolom) {
        if (koneksidb == null) return "";
        Pattern pola = Pattern.compile("^(\\D*)(\\d+)$");
        long maks = -1;
        String awalan = "";
        int lebar = 1;
        try (Statement st = koneksidb.createStatement();
             ResultSet rs = st.executeQuery("SELECT " + q(kolom) + " FROM " + q(tabel))) {
            while (rs.next()) {
                String v = rs.getString(1);
                if (v == null) continue;
                Matcher m = pola.matcher(v.trim());
                if (m.matches() && m.group(2).length() <= 18) {
                    long nomor = Long.parseLong(m.group(2));
                    if (nomor > maks) {
                        maks = nomor;
                        awalan = m.group(1);
                        lebar = m.group(2).length();
                    }
                }
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal membuat ID: " + e.getMessage());
            return "";
        }
        if (maks < 0) {
            // tabel masih kosong: beri awalan bawaan untuk tabel yang polanya sudah diketahui
            if (tabel.equalsIgnoreCase("pemesanan")) return "PMS001";
            if (tabel.equalsIgnoreCase("jadwal_perawat")) return "JDW001";
            return "";
        }
        return awalan + String.format("%0" + lebar + "d", maks + 1);
    }

    // ===================== CREATE =====================
    public boolean simpan(String tabel, List<Kolom> kolom, Map<String, String> nilai) {
        if (koneksidb == null) return false;
        List<Kolom> dipakai = new ArrayList<>();
        for (Kolom k : kolom) {
            String v = nilai.get(k.nama);
            if (v != null && !v.trim().isEmpty()) dipakai.add(k);   // kolom kosong -> nilai default DB
        }
        try {
            String sql;
            if (dipakai.isEmpty()) {
                sql = "INSERT INTO " + q(tabel) + " () VALUES ()";
            } else {
                List<String> nama = new ArrayList<>();
                List<String> tanda = new ArrayList<>();
                for (Kolom k : dipakai) {
                    nama.add(q(k.nama));
                    tanda.add("?");
                }
                sql = "INSERT INTO " + q(tabel) + " (" + String.join(", ", nama) + ") VALUES ("
                        + String.join(", ", tanda) + ")";
            }
            try (PreparedStatement ps = koneksidb.prepareStatement(sql)) {
                for (int i = 0; i < dipakai.size(); i++) {
                    ps.setString(i + 1, nilai.get(dipakai.get(i).nama).trim());
                }
                ps.executeUpdate();
            }
            JOptionPane.showMessageDialog(null, "Data berhasil disimpan");
            return true;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal menyimpan: " + e.getMessage());
            return false;
        }
    }

    // ===================== UPDATE =====================
    // kunciAsli = nilai seluruh kolom pada baris yang dipilih (sebelum diubah)
    public boolean ubah(String tabel, List<Kolom> kolom, Map<String, String> nilai,
                        Map<String, String> kunciAsli) {
        if (koneksidb == null) return false;
        boolean adaPk = adaPk(kolom);
        List<Kolom> diubah = new ArrayList<>();
        for (Kolom k : kolom) {
            if (!adaPk || !k.pk) diubah.add(k);
        }
        if (diubah.isEmpty()) {
            JOptionPane.showMessageDialog(null,
                    "Tabel ini hanya berisi kolom kunci, jadi tidak ada yang bisa diubah.\n"
                    + "Gunakan Hapus lalu Simpan untuk mengganti datanya.");
            return false;
        }
        try {
            List<String> set = new ArrayList<>();
            for (Kolom k : diubah) set.add(q(k.nama) + " = ?");
            String sql = "UPDATE " + q(tabel) + " SET " + String.join(", ", set) + where(kolom);
            try (PreparedStatement ps = koneksidb.prepareStatement(sql)) {
                int idx = 1;
                for (Kolom k : diubah) {
                    String v = nilai.get(k.nama);
                    if (v == null || v.trim().isEmpty()) {
                        if (k.bolehNull) ps.setNull(idx++, Types.NULL);
                        else ps.setString(idx++, "");
                    } else {
                        ps.setString(idx++, v.trim());
                    }
                }
                isiKunci(ps, idx, kolom, kunciAsli);
                ps.executeUpdate();
            }
            JOptionPane.showMessageDialog(null, "Data berhasil diubah");
            return true;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Gagal mengubah: " + e.getMessage());
            return false;
        }
    }

    // ===================== DELETE =====================
    public boolean hapus(String tabel, List<Kolom> kolom, Map<String, String> kunciAsli) {
        if (koneksidb == null) return false;
        try {
            String sql = "DELETE FROM " + q(tabel) + where(kolom);
            try (PreparedStatement ps = koneksidb.prepareStatement(sql)) {
                isiKunci(ps, 1, kolom, kunciAsli);
                ps.executeUpdate();
            }
            JOptionPane.showMessageDialog(null, "Data berhasil dihapus");
            return true;
        } catch (Exception e) {
            // contoh: data masih dipakai tabel lain (foreign key)
            JOptionPane.showMessageDialog(null, "Gagal menghapus: " + e.getMessage());
            return false;
        }
    }

    // ===================== KUNCI BARIS =====================
    private boolean adaPk(List<Kolom> kolom) {
        for (Kolom k : kolom) if (k.pk) return true;
        return false;
    }

    // WHERE memakai primary key; kalau tabel tidak punya PK, pakai semua kolom (null-safe)
    private String where(List<Kolom> kolom) {
        boolean adaPk = adaPk(kolom);
        List<String> syarat = new ArrayList<>();
        for (Kolom k : kolom) {
            if (!adaPk || k.pk) syarat.add(q(k.nama) + (adaPk ? " = ?" : " <=> ?"));
        }
        return " WHERE " + String.join(" AND ", syarat);
    }

    private void isiKunci(PreparedStatement ps, int idx, List<Kolom> kolom,
                          Map<String, String> kunciAsli) throws Exception {
        boolean adaPk = adaPk(kolom);
        for (Kolom k : kolom) {
            if (!adaPk || k.pk) {
                ps.setString(idx++, kunciAsli.get(k.nama));
            }
        }
    }
}