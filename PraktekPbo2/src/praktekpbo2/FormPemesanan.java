package praktekpbo2;

import crud.crud;
import crud.crud.Kolom;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

public class FormPemesanan extends JFrame {

    private final crud db = new crud();

    // Pilihan tetap untuk kolom tertentu (format "kode - keterangan", yang disimpan hanya kode)
    private static final Map<String, String[]> OPSI = new HashMap<>();
    static {
        OPSI.put("pemesanan.hari_pemesanan",
                new String[]{"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"});
        OPSI.put("pemesanan.status_pemesanan", new String[]{"0 - Belum Bayar", "1 - Lunas"});
    }

    private JComboBox<String> cmbTabel;
    private JLabel lblJudul, lblJumlah;
    private JPanel panelForm;
    private JTable tabel;

    private String tabelAktif;
    private List<Kolom> kolom;
    private final Map<String, JComponent> input = new LinkedHashMap<>();
    private boolean sedangMemuat = false;

    public FormPemesanan() {
        setTitle("Klinik GoCare");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(980, 720);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        add(buatHeader(), BorderLayout.NORTH);
        add(buatPanelTengah(), BorderLayout.CENTER);
        add(buatTabel(), BorderLayout.SOUTH);

        isiDaftarTabel();
    }

    // ---------- Header + pemilih tabel ----------
    private JPanel buatHeader() {
        JPanel header = new JPanel();
        header.setBackground(new Color(0, 150, 136));
        lblJudul = new JLabel("KLINIK GOCARE");
        lblJudul.setFont(new Font("Segoe UI", Font.BOLD, 18));
        lblJudul.setForeground(Color.WHITE);
        header.setBorder(BorderFactory.createEmptyBorder(12, 10, 12, 10));
        header.add(lblJudul);

        cmbTabel = new JComboBox<>();
        cmbTabel.setPreferredSize(new Dimension(220, 28));
        cmbTabel.addActionListener(e -> {
            if (!sedangMemuat && cmbTabel.getSelectedItem() != null) {
                gantiTabel(cmbTabel.getSelectedItem().toString());
            }
        });
        lblJumlah = new JLabel(" ");

        JLabel lblPilih = new JLabel("Pilih Tabel:");
        lblPilih.setFont(lblPilih.getFont().deriveFont(Font.BOLD));
        JPanel pemilih = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        pemilih.setBorder(BorderFactory.createEmptyBorder(0, 15, 0, 15));
        pemilih.add(lblPilih);
        pemilih.add(cmbTabel);
        pemilih.add(lblJumlah);

        JPanel atas = new JPanel(new BorderLayout());
        atas.add(header, BorderLayout.NORTH);
        atas.add(pemilih, BorderLayout.SOUTH);
        return atas;
    }

    // ---------- Form input (dibangun ulang tiap ganti tabel) + tombol ----------
    private JPanel buatPanelTengah() {
        panelForm = new JPanel(new GridBagLayout());
        panelForm.setBorder(BorderFactory.createEmptyBorder(5, 20, 5, 20));

        JPanel pembungkus = new JPanel(new BorderLayout());
        pembungkus.add(panelForm, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(pembungkus);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JButton btnSimpan = new JButton("Simpan");
        JButton btnUbah = new JButton("Ubah");
        JButton btnHapus = new JButton("Hapus");
        JButton btnBersih = new JButton("Bersihkan");

        btnSimpan.addActionListener(e -> simpan());
        btnUbah.addActionListener(e -> ubah());
        btnHapus.addActionListener(e -> hapus());
        btnBersih.addActionListener(e -> bersihkan());

        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        tombol.add(btnSimpan);
        tombol.add(btnUbah);
        tombol.add(btnHapus);
        tombol.add(btnBersih);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(tombol, BorderLayout.SOUTH);
        return panel;
    }

    private JScrollPane buatTabel() {
        tabel = new JTable();
        tabel.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabel.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tabel.getSelectedRow() >= 0) {
                isiFormDariTabel(tabel.getSelectedRow());
            }
        });
        JScrollPane sp = new JScrollPane(tabel);
        sp.setPreferredSize(new Dimension(900, 240));
        return sp;
    }

    // ---------- Ganti tabel ----------
    private void isiDaftarTabel() {
        sedangMemuat = true;
        cmbTabel.removeAllItems();
        for (String t : db.daftarTabel()) {
            cmbTabel.addItem(t);
        }
        if (cmbTabel.getItemCount() > 0) {
            cmbTabel.setSelectedItem("pemesanan");       // tampilan awal seperti sebelumnya
            if (cmbTabel.getSelectedItem() == null) cmbTabel.setSelectedIndex(0);
        }
        sedangMemuat = false;
        if (cmbTabel.getSelectedItem() != null) {
            gantiTabel(cmbTabel.getSelectedItem().toString());
        }
    }

    private void gantiTabel(String nama) {
        tabelAktif = nama;
        kolom = db.ambilKolom(nama);
        setTitle("Klinik GoCare - Data " + crud.label(nama));
        lblJudul.setText("DATA " + crud.label(nama).toUpperCase() + " - KLINIK GOCARE");
        bangunForm();
        muatTabel();
        bersihkan();
    }

    private void bangunForm() {
        panelForm.removeAll();
        input.clear();
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 5, 5, 5);
        g.fill = GridBagConstraints.HORIZONTAL;

        for (int i = 0; i < kolom.size(); i++) {
            Kolom k = kolom.get(i);
            JComponent komponen = buatInput(k);
            input.put(k.nama, komponen);

            g.gridy = i / 2;
            int sisi = (i % 2) * 2;
            g.gridx = sisi;
            g.weightx = 0;
            panelForm.add(new JLabel(labelKolom(k)), g);
            g.gridx = sisi + 1;
            g.weightx = 1;
            panelForm.add(komponen, g);
        }
        panelForm.revalidate();
        panelForm.repaint();
    }

    private String labelKolom(Kolom k) {
        String teks = crud.label(k.nama);
        switch (k.tipe) {
            case "date": teks += " (yyyy-MM-dd)"; break;
            case "time": teks += " (HH:mm:ss)"; break;
            case "datetime": case "timestamp": teks += " (yyyy-MM-dd HH:mm:ss)"; break;
            default: break;
        }
        return teks;
    }

    // Pilih jenis input: combo (pilihan tetap / enum / foreign key) atau text field
    private JComponent buatInput(Kolom k) {
        String[] tetap = OPSI.get(tabelAktif + "." + k.nama);
        if (tetap != null) {
            return new JComboBox<>(tetap);
        }
        if (!k.pilihan.isEmpty()) {
            JComboBox<String> cmb = new JComboBox<>();
            if (k.bolehNull) cmb.addItem("");
            for (String p : k.pilihan) cmb.addItem(p);
            return cmb;
        }
        if (k.fkTabel != null) {
            JComboBox<String> cmb = new JComboBox<>();
            if (k.bolehNull) cmb.addItem("");
            for (String p : db.ambilNilaiKolom(k.fkTabel, k.fkKolom)) cmb.addItem(p);
            return cmb;
        }
        return new JTextField(15);
    }

    // ---------- Helper nilai input ----------
    private boolean opsiTetap(Kolom k) {
        return OPSI.containsKey(tabelAktif + "." + k.nama);
    }

    private String ambilNilai(Kolom k) {
        JComponent c = input.get(k.nama);
        if (c instanceof JComboBox) {
            Object o = ((JComboBox<?>) c).getSelectedItem();
            String s = o == null ? "" : o.toString();
            int p = s.indexOf(" - ");
            if (opsiTetap(k) && p > 0) s = s.substring(0, p);
            return s;
        }
        return ((JTextField) c).getText().trim();
    }

    @SuppressWarnings("unchecked")
    private void setNilai(Kolom k, String nilai) {
        String v = nilai == null ? "" : nilai;
        JComponent c = input.get(k.nama);
        if (c instanceof JComboBox) {
            JComboBox<String> cmb = (JComboBox<String>) c;
            for (int i = 0; i < cmb.getItemCount(); i++) {
                String item = cmb.getItemAt(i);
                if (item.equals(v) || (opsiTetap(k) && item.startsWith(v + " - "))) {
                    cmb.setSelectedIndex(i);
                    return;
                }
            }
            if (!v.isEmpty()) {          // nilai di database belum ada di pilihan
                cmb.addItem(v);
                cmb.setSelectedItem(v);
            } else if (cmb.getItemCount() > 0) {
                cmb.setSelectedIndex(0);
            }
        } else {
            ((JTextField) c).setText(v);
        }
    }

    private String teks(Object o) {
        return o == null ? "" : o.toString();
    }

    private void muatTabel() {
        tabel.setModel(db.tampilData(tabelAktif, kolom));
        lblJumlah.setText("Jumlah data: " + tabel.getRowCount());
    }

    // Saat baris dipilih, kolom primary key dikunci (tidak boleh diganti)
    private void aturKunci(boolean modeUbah) {
        for (Kolom k : kolom) {
            JComponent c = input.get(k.nama);
            if (modeUbah) {
                c.setEnabled(!k.pk);
            } else {
                c.setEnabled(!k.otomatis);
            }
        }
    }

    private void isiFormDariTabel(int baris) {
        for (int i = 0; i < kolom.size(); i++) {
            setNilai(kolom.get(i), teks(tabel.getValueAt(baris, i)));
        }
        aturKunci(true);
    }

    private void bersihkan() {
        if (kolom == null) return;
        tabel.clearSelection();
        for (Kolom k : kolom) {
            JComponent c = input.get(k.nama);
            if (c instanceof JComboBox) {
                JComboBox<?> cmb = (JComboBox<?>) c;
                if (cmb.getItemCount() > 0) cmb.setSelectedIndex(0);
            } else {
                boolean angkaBiasa = k.numerik() && !k.bolehNull && !k.pk && !k.otomatis;
                ((JTextField) c).setText(angkaBiasa ? "0" : "");
            }
        }
        aturKunci(false);

        // ID otomatis untuk primary key tunggal bertipe teks/angka
        int jumlahPk = 0;
        Kolom pk = null;
        for (Kolom k : kolom) {
            if (k.pk) {
                jumlahPk++;
                pk = k;
            }
        }
        if (jumlahPk == 1 && !pk.otomatis && pk.fkTabel == null && input.get(pk.nama) instanceof JTextField) {
            ((JTextField) input.get(pk.nama)).setText(db.buatIdBaru(tabelAktif, pk.nama));
        }
    }

    // Validasi input; return false kalau ada yang salah
    private boolean valid() {
        for (Kolom k : kolom) {
            String v = ambilNilai(k);
            if (k.wajib && v.isEmpty()) {
                JOptionPane.showMessageDialog(this, crud.label(k.nama) + " wajib diisi."
                        + (k.fkTabel != null ? "\nIsi dulu tabel " + k.fkTabel + " jika pilihannya kosong." : ""));
                return false;
            }
            if (k.numerik() && !v.isEmpty()) {
                try {
                    new BigDecimal(v);
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, crud.label(k.nama) + " harus berupa angka.");
                    return false;
                }
            }
        }
        return true;
    }

    private Map<String, String> nilaiForm() {
        Map<String, String> nilai = new LinkedHashMap<>();
        for (Kolom k : kolom) {
            nilai.put(k.nama, ambilNilai(k));
        }
        return nilai;
    }

    // Nilai asli baris yang sedang dipilih (untuk WHERE saat ubah/hapus)
    private Map<String, String> kunciTerpilih() {
        Map<String, String> asli = new LinkedHashMap<>();
        int baris = tabel.getSelectedRow();
        for (int i = 0; i < kolom.size(); i++) {
            Object o = tabel.getValueAt(baris, i);
            asli.put(kolom.get(i).nama, o == null ? null : o.toString());
        }
        return asli;
    }

    // ---------- Aksi tombol ----------
    private void simpan() {
        if (kolom == null || !valid()) return;
        if (db.simpan(tabelAktif, kolom, nilaiForm())) {
            muatTabel();
            bersihkan();
        }
    }

    private void ubah() {
        if (kolom == null) return;
        if (tabel.getSelectedRow() < 0) {
            JOptionPane.showMessageDialog(this, "Pilih data di tabel terlebih dahulu.");
            return;
        }
        if (!valid()) return;
        if (db.ubah(tabelAktif, kolom, nilaiForm(), kunciTerpilih())) {
            muatTabel();
            bersihkan();
        }
    }

    private void hapus() {
        if (kolom == null) return;
        if (tabel.getSelectedRow() < 0) {
            JOptionPane.showMessageDialog(this, "Pilih data di tabel terlebih dahulu.");
            return;
        }
        int pilih = JOptionPane.showConfirmDialog(this, "Yakin hapus data yang dipilih?",
                "Konfirmasi", JOptionPane.YES_NO_OPTION);
        if (pilih == JOptionPane.YES_OPTION && db.hapus(tabelAktif, kolom, kunciTerpilih())) {
            muatTabel();
            bersihkan();
        }
    }
}