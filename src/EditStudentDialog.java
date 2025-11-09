import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * A modal JDialog to edit an existing student.
 * It fetches the student's data on load and updates
 * both the 'users' and 'students' tables.
 */
public class EditStudentDialog extends JDialog {

    // GUI Components
    private JTextField nameField;
    private JTextField rollNumberField;
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JCheckBox changePasswordCheckBox;
    private JButton saveButton;
    private JButton cancelButton;

    // Data
    private int studentId;
    private int userId; // We need this to update the 'users' table
    private boolean savedSuccessfully = false;

    public EditStudentDialog(Frame owner, int studentId) {
        super(owner, "Edit Student", true); // Modal
        this.studentId = studentId;

        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // --- Form Fields ---
        gbc.gridx = 0; gbc.gridy = 0;
        add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1;
        nameField = new JTextField(20);
        add(nameField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        add(new JLabel("Roll Number:"), gbc);
        gbc.gridx = 1;
        rollNumberField = new JTextField(20);
        add(rollNumberField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        usernameField = new JTextField(20);
        add(usernameField, gbc);

        // --- Password Fields ---
        gbc.gridx = 0; gbc.gridy = 3;
        changePasswordCheckBox = new JCheckBox("Change Password");
        add(changePasswordCheckBox, gbc);

        gbc.gridx = 1; gbc.gridy = 3;
        passwordField = new JPasswordField(20);
        passwordField.setEnabled(false); // Disabled by default
        add(passwordField, gbc);
        
        // Enable/disable password field based on checkbox
        changePasswordCheckBox.addActionListener(e -> {
            passwordField.setEnabled(changePasswordCheckBox.isSelected());
        });

        // --- Buttons ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveButton = new JButton("Save Changes");
        cancelButton = new JButton("Cancel");
        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        add(buttonPanel, gbc);

        // --- Action Listeners ---
        saveButton.addActionListener(e -> saveChanges());
        cancelButton.addActionListener(e -> dispose());

        // --- Load existing data ---
        loadStudentData();

        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Fetches the student's current data from the DB and fills the form.
     */
    private void loadStudentData() {
        // This query JOINS students and users to get all info
        String sql = "SELECT s.full_name, s.roll_number, u.username, u.user_id " +
                     "FROM students s " +
                     "JOIN users u ON s.user_id = u.user_id " +
                     "WHERE s.student_id = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, studentId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    // Populate the fields
                    nameField.setText(rs.getString("full_name"));
                    rollNumberField.setText(rs.getString("roll_number"));
                    usernameField.setText(rs.getString("username"));
                    
                    // Store the user_id for the UPDATE query
                    this.userId = rs.getInt("user_id");
                } else {
                    JOptionPane.showMessageDialog(this, "Could not find student data.",
                            "Load Error", JOptionPane.ERROR_MESSAGE);
                    dispose(); // Close dialog if student not found
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading student data: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
            dispose();
        }
    }

    /**
     * Saves the changes to the database in a transaction.
     */
    private void saveChanges() {
        String fullName = nameField.getText();
        String rollNumber = rollNumberField.getText();
        String username = usernameField.getText();

        // --- Validation ---
        if (fullName.isEmpty() || rollNumber.isEmpty() || username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Name, Roll Number, and Username are required.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        boolean changePassword = changePasswordCheckBox.isSelected();
        String password = new String(passwordField.getPassword());
        
        if (changePassword && password.isEmpty()) {
             JOptionPane.showMessageDialog(this, "Please enter a new password or uncheck the box.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // --- Database Transaction ---
        Connection conn = null;
        try {
            conn = DatabaseConnector.getConnection();
            conn.setAutoCommit(false); // Start transaction

            // 1. Update 'students' table
            String sqlStudent = "UPDATE students SET full_name = ?, roll_number = ? WHERE student_id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sqlStudent)) {
                stmt.setString(1, fullName);
                stmt.setString(2, rollNumber);
                stmt.setInt(3, studentId);
                stmt.executeUpdate();
            }

            // 2. Update 'users' table (password is optional)
            String sqlUser;
            if (changePassword) {
                sqlUser = "UPDATE users SET username = ?, password = ? WHERE user_id = ?";
            } else {
                sqlUser = "UPDATE users SET username = ? WHERE user_id = ?";
            }
            
            try (PreparedStatement stmt = conn.prepareStatement(sqlUser)) {
                stmt.setString(1, username);
                if (changePassword) {
                    stmt.setString(2, password);
                    stmt.setInt(3, this.userId);
                } else {
                    stmt.setInt(2, this.userId);
                }
                stmt.executeUpdate();
            }
            
            // 3. Commit transaction
            conn.commit();
            savedSuccessfully = true;
            JOptionPane.showMessageDialog(this, "Student updated successfully!");
            dispose(); // Close

        } catch (SQLException ex) {
            try {
                if (conn != null) conn.rollback(); // Roll back on error
            } catch (SQLException e) { e.printStackTrace(); }
            
             // Check for common errors
            if (ex.getMessage().contains("Duplicate entry") && ex.getMessage().contains("username")) {
                 JOptionPane.showMessageDialog(this, "Error: This username already exists.", 
                         "Database Error", JOptionPane.ERROR_MESSAGE);
            } else if (ex.getMessage().contains("Duplicate entry") && ex.getMessage().contains("roll_number")) {
                JOptionPane.showMessageDialog(this, "Error: This Roll Number already exists in this section.", 
                         "Database Error", JOptionPane.ERROR_MESSAGE);
            } else {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(), 
                        "Database Error", JOptionPane.ERROR_MESSAGE);
            }
        } finally {
             try {
                if (conn != null) {
                    conn.setAutoCommit(true);
                    conn.close();
                }
            } catch (SQLException e) { e.printStackTrace(); }
        }
    }

    public boolean isSavedSuccessfully() {
        return savedSuccessfully;
    }
}