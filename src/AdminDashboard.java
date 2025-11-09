import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class AdminDashboard extends JFrame {

    // GUI Components for creating teachers
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JButton createButton;

    // GUI Components for listing teachers
    private JTable teacherTable;
    private DefaultTableModel tableModel;

    public AdminDashboard() {
        setTitle("Admin Dashboard - Manage Teachers");
        setSize(600, 400);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Create Teacher Form) ---
        JPanel createPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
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
        createButton.addActionListener(e -> createTeacher());
        loadTeachers();
    }

    /**
     * Fetches all teachers from the DB and shows them in the table.
     */
    private void loadTeachers() {
        tableModel.setRowCount(0); // Clear the table
        String sql = "SELECT user_id, username FROM users WHERE user_type = 'Teacher'";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                Vector<Object> row = new Vector<>();
                row.add(rs.getInt("user_id"));
                row.add(rs.getString("username"));
                tableModel.addRow(row);
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading teachers: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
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

        String sql = "INSERT INTO users (username, password, user_type) VALUES (?, ?, 'Teacher')";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, username);
            stmt.setString(2, password);
            
            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected > 0) {
                JOptionPane.showMessageDialog(this, "Teacher created successfully!");
                usernameField.setText("");
                passwordField.setText("");
                loadTeachers(); // Refresh the table
            }

        } catch (SQLException ex) {
            // Check for duplicate username
            if (ex.getMessage().contains("Duplicate entry")) {
                JOptionPane.showMessageDialog(this, "This username already exists.",
                        "Database Error", JOptionPane.ERROR_MESSAGE);
            } else {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Database Error: " + ex.getMessage(),
                        "Database Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}