package praktekpbo2;

import javax.swing.SwingUtilities;

public class PraktekPbo2 {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new FormPemesanan().setVisible(true));
    }
}