import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class AdminDashboard extends JFrame {

    // GUI Components
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JButton createButton;
    private JTable teacherTable;
    private DefaultTableModel tableModel;
    private JPanel createPanel; // Panel to disable

    public AdminDashboard() {
        setTitle("Admin Dashboard - Manage Teachers");
        setSize(600, 400);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Create Teacher Form) ---
        createPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        createPanel.setBorder(BorderFactory.createTitledBorder("Create New Teacher"));
        
        createPanel.add(new JLabel("Username:"));
        usernameField = new JTextField(10);
        createPanel.add(usernameField);
        
        createPanel.add(new JLabel("Password:"));
        passwordField = new JPasswordField(10);
        createPanel.add(passwordField);
        
        createButton = new JButton("Create Teacher");
        createPanel.add(createButton);
        
        add(createPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Teacher List) ---
        String[] columnNames = {"User ID", "Username"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        teacherTable = new JTable(tableModel);
        
        JScrollPane scrollPane = new JScrollPane(teacherTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Existing Teachers"));
        add(scrollPane, BorderLayout.CENTER);

        // --- 3. Add Listeners and Load Data ---
        createButton.addActionListener(e -> createTeacher()); // Now a SwingWorker
        loadTeachers(); // Now a SwingWorker
    }

    private void setControlsEnabled(boolean enabled) {
        // Disable all components in the top panel
        for (Component c : createPanel.getComponents()) {
            c.setEnabled(enabled);
        }
        teacherTable.setEnabled(enabled);
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    /**
     * Fetches all teachers from the DB and shows them in the table.
     */
    private void loadTeachers() {
        setControlsEnabled(false);
        tableModel.setRowCount(0); // Clear the table

        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
                String sql = "SELECT user_id, username FROM users WHERE user_type = 'Teacher'";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql);
                     ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        Vector<Object> row = new Vector<>();
                        row.add(rs.getInt("user_id"));
                        row.add(rs.getString("username"));
                        rows.add(row);
                    }
                }
                return rows;
            }

            @Override
            protected void done() {
                try {
                    Vector<Vector<Object>> rows = get();
                    for (Vector<Object> row : rows) {
                        tableModel.addRow(row);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(AdminDashboard.this, "Error loading teachers: " + ex.getMessage(),
                            "Database Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setControlsEnabled(true);
                }
            }
        };
        worker.execute();
    }

    /**
     * Creates a new teacher in the 'users' table.
     */
    private void createTeacher() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Username and Password cannot be empty.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setControlsEnabled(false);

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                String sql = "INSERT INTO users (username, password, user_type) VALUES (?, ?, 'Teacher')";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, username);
                    stmt.setString(2, password);
                    stmt.executeUpdate();
                    return null; // Success
                } catch (SQLException ex) {
                    if (ex.getMessage().contains("Duplicate entry")) {
                        return "This username already exists.";
                    }
                    throw ex; // Re-throw other errors
                }
            }

            @Override
            protected void done() {
                try {
                    String errorMessage = get(); // Will be null on success
                    if (errorMessage == null) {
                        JOptionPane.showMessageDialog(AdminDashboard.this, "Teacher created successfully!");
                        usernameField.setText("");
                        passwordField.setText("");
                        loadTeachers(); // Refresh the table (this will re-disable controls)
                    } else {
                        JOptionPane.showMessageDialog(AdminDashboard.this, errorMessage, "Database Error", JOptionPane.ERROR_MESSAGE);
                        setControlsEnabled(true); // Re-enable controls on failure
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(AdminDashboard.this, "Database Error: " + ex.getMessage(),
                            "Database Error", JOptionPane.ERROR_MESSAGE);
                    setControlsEnabled(true); // Re-enable controls on failure
                }
                // Note: loadTeachers() will call setControlsEnabled(true) when it finishes
            }
        };
        worker.execute();
    }
}