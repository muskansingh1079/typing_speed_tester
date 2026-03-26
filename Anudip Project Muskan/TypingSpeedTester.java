import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class TypingSpeedTester extends JFrame {
    private static final String DB_URL = "jdbc:mysql://localhost:3306/typing_test?useSSL=false&serverTimezone=UTC";
    private static final String DB_USER = "typer";
    private static final String DB_PASS = "typerpwd";

    private final String targetText = "Write this exact phrase to measure your typing speed and accuracy.";
    private JTextArea targetArea;
    private JTextArea inputArea;
    private JLabel statusLabel;
    private JButton clearBtn;
    private JButton saveBtn;
    private JButton refreshLeaderboardBtn;
    private JTable leaderboard;
    private Instant startTime;
    private boolean started = false;
    private double lastWpm;
    private double lastAcc;

    public TypingSpeedTester() {
        setTitle("Typing Speed Tester");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 620);
        setLocationRelativeTo(null);
        buildUI();
        ensureTableExists();
        refreshLeaderboard();
    }

    private void buildUI() {
        setLayout(new BorderLayout(8, 8));
        JPanel top = new JPanel(new GridLayout(1, 2, 8, 8));

        targetArea = new JTextArea(targetText);
        targetArea.setEditable(false);
        targetArea.setLineWrap(true);
        targetArea.setWrapStyleWord(true);
        targetArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 16));
        targetArea.setBorder(BorderFactory.createTitledBorder("Text to Type"));
        top.add(new JScrollPane(targetArea));

        inputArea = new JTextArea();
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 16));
        inputArea.setBorder(BorderFactory.createTitledBorder("Your Input"));
        inputArea.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { onTyping(); }
            public void removeUpdate(DocumentEvent e) { onTyping(); }
            public void changedUpdate(DocumentEvent e) { onTyping(); }
        });
        top.add(new JScrollPane(inputArea));
        add(top, BorderLayout.NORTH);

        statusLabel = new JLabel("Start typing to begin timer");
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        add(statusLabel, BorderLayout.CENTER);

        clearBtn = new JButton("Clear");
        clearBtn.addActionListener(e -> resetTest());

        saveBtn = new JButton("Save Result");
        saveBtn.setEnabled(false);
        saveBtn.addActionListener(e -> saveResult());

        refreshLeaderboardBtn = new JButton("Refresh Leaderboard");
        refreshLeaderboardBtn.addActionListener(e -> refreshLeaderboard());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(clearBtn);
        controls.add(saveBtn);
        controls.add(refreshLeaderboardBtn);
        add(controls, BorderLayout.SOUTH);

        String[] cols = {"Rank", "Name", "WPM", "Accuracy (%)", "Chars", "Correct", "Time(s)", "Date"};
        leaderboard = new JTable(new Object[0][0], cols);
        add(new JScrollPane(leaderboard), BorderLayout.EAST);
    }

    private void onTyping() {
        if (!started) {
            started = true;
            startTime = Instant.now();
        }
        String typed = inputArea.getText();
        int typedLen = typed.length();
        if (typedLen == 0) {
            statusLabel.setText("Keep typing...");
            return;
        }

        long diffMs = Duration.between(startTime, Instant.now()).toMillis();
        double seconds = Math.max(1, diffMs / 1000.0);
        int correctChars = calculateCorrectChars(typed);
        double accuracy = typedLen == 0 ? 0 : (correctChars * 100.0 / typedLen);
        double wpm = (typedLen / 5.0) * (60.0 / seconds);

        lastWpm = wpm;
        lastAcc = accuracy;
        statusLabel.setText(String.format("WPM: %.1f   Accuracy: %.1f%%   Time: %.1fs", wpm, accuracy, seconds));
        saveBtn.setEnabled(true);
    }

    private int calculateCorrectChars(String typed) {
        int correct = 0;
        for (int i = 0; i < Math.min(typed.length(), targetText.length()); i++) {
            if (typed.charAt(i) == targetText.charAt(i)) correct++;
        }
        return correct;
    }

    private void resetTest() {
        inputArea.setText("");
        statusLabel.setText("Start typing to begin timer");
        started = false;
        saveBtn.setEnabled(false);
    }

    private void ensureTableExists() {
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             Statement s = conn.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS results ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY,"
                    + "name VARCHAR(100) NOT NULL,"
                    + "wpm DOUBLE NOT NULL,"
                    + "accuracy DOUBLE NOT NULL,"
                    + "totalChars INT NOT NULL,"
                    + "correctChars INT NOT NULL,"
                    + "elapsedSeconds DOUBLE NOT NULL,"
                    + "testDate DATETIME DEFAULT CURRENT_TIMESTAMP"
                    + ")");
        } catch (SQLException ex) {
            showError("DB init error: " + ex.getMessage());
        }
    }

    private void saveResult() {
        String name = JOptionPane.showInputDialog(this, "Enter your name:", "Save Score", JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.trim().isEmpty()) return;
        String typed = inputArea.getText();
        int totalChars = typed.length();
        int correctChars = calculateCorrectChars(typed);
        double timeSec = Duration.between(startTime, Instant.now()).toMillis() / 1000.0;

        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             PreparedStatement ps = conn.prepareStatement("INSERT INTO results(name,wpm,accuracy,totalChars,correctChars,elapsedSeconds) VALUES (?,?,?,?,?,?)")) {
            ps.setString(1, name.trim());
            ps.setDouble(2, lastWpm);
            ps.setDouble(3, lastAcc);
            ps.setInt(4, totalChars);
            ps.setInt(5, correctChars);
            ps.setDouble(6, timeSec);
            ps.executeUpdate();
            JOptionPane.showMessageDialog(this, "Saved: " + name + " - WPM " + String.format("%.1f", lastWpm));
            refreshLeaderboard();
            saveBtn.setEnabled(false);
        } catch (SQLException ex) {
            showError("DB save error: " + ex.getMessage());
        }
    }

    private void refreshLeaderboard() {
        List<Object[]> rows = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             Statement s = conn.createStatement();
             ResultSet rs = s.executeQuery("SELECT name,wpm,accuracy,totalChars,correctChars,elapsedSeconds,testDate FROM results ORDER BY wpm DESC, accuracy DESC LIMIT 10")) {
            int rank = 1;
            while (rs.next()) {
                rows.add(new Object[]{
                        rank++,
                        rs.getString("name"),
                        String.format("%.1f", rs.getDouble("wpm")),
                        String.format("%.1f", rs.getDouble("accuracy")),
                        rs.getInt("totalChars"),
                        rs.getInt("correctChars"),
                        String.format("%.2f", rs.getDouble("elapsedSeconds")),
                        rs.getTimestamp("testDate").toString()
                });
            }
            Object[] colNames = {"Rank", "Name", "WPM", "Accuracy (%)", "Chars", "Correct", "Time(s)", "Date"};
            Object[][] data = rows.toArray(new Object[0][]);
            leaderboard.setModel(new javax.swing.table.DefaultTableModel(data, colNames) {
                public boolean isCellEditable(int row, int col) {
                    return false;
                }
            });
        } catch (SQLException ex) {
            showError("DB query error: " + ex.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            JOptionPane.showMessageDialog(null, "JDBC Driver not found. Add mysql-connector-java to classpath.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            TypingSpeedTester app = new TypingSpeedTester();
            app.setVisible(true);
        });
    }
}
