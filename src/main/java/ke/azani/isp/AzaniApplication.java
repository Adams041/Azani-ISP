package ke.azani.isp;

import ke.azani.isp.config.Database;
import ke.azani.isp.config.DatabaseConfig;
import ke.azani.isp.service.AzaniService;
import ke.azani.isp.ui.AzaniWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class AzaniApplication {
    private AzaniApplication() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Swing's cross-platform look and feel remains available.
            }
            Database database = new Database(DatabaseConfig.fromEnvironment());
            new AzaniWindow(new AzaniService(database)).show();
        });
    }
}
