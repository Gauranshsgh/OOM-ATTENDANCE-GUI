import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class EditStudentDialog extends JDialog {

    private JTextField nameField, rollNumberField, usernameField;
    private JPasswordField passwordField;
    private JCheckBox changePasswordCheckBox;
    private JButton saveButton, cancelButton;
    private JPanel formPanel; // Panel to disable

    private int studentId;
    private int userId; 
    private boolean savedSuccessfully = false;
    
    // Helper class to store loaded data
    private static class StudentData {
        String fullName, rollNumber, username;
        int userId;
    }

    public EditStudentDialog(Frame owner, int studentId) {
        super(owner, "Edit Student", true); 
        this.studentId = studentId;

        formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // --- Form Fields ---
        gbc.gridx = 0; gbc.gridy = 0; formPanel.add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1; nameField = new JTextField(20); formPanel.add(nameField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; formPanel.add(new JLabel("Roll Number:"), gbc);
        gbc.gridx = 1; rollNumberField = new JTextField(20); formPanel.add(rollNumberField, gbc);

        gbc.gridx = 0; gbc.gridy = 2; formPanel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; usernameField = new JTextField(20); formPanel.add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 3; changePasswordCheckBox = new JCheckBox("Change Password"); formPanel.add(changePasswordCheckBox, gbc);
        gbc.gridx = 1; gbc.gridy = 3;
        passwordField = new JPasswordField(20);
        passwordField.setEnabled(false); 
        formPanel.add(passwordField, gbc);
        
        changePasswordCheckBox.addActionListener(e -> passwordField.setEnabled(changePasswordCheckBox.isSelected()));

        // --- Buttons ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveButton = new JButton("Save Changes");
        cancelButton = new JButton("Cancel");
        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        formPanel.add(buttonPanel, gbc);
        
        add(formPanel); // Add the main panel to the dialog

        saveButton.addActionListener(e -> saveChanges());
        cancelButton.addActionListener(e -> dispose());

        loadStudentData(); // Now a SwingWorker

        pack();
        setLocationRelativeTo(owner);
    }
    
    private void setControlsEnabled(boolean enabled) {
        // Disable all components in the form panel
        for (Component c : formPanel.getComponents()) {
            c.setEnabled(enabled);
        }
        // Special case for password field
        if (enabled) {
            passwordField.setEnabled(changePasswordCheckBox.isSelected());
        } else {
            passwordField.setEnabled(false);
        }
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    private void loadStudentData() {
        setControlsEnabled(false);
        
        SwingWorker<StudentData, Void> worker = new SwingWorker<>() {
            @Override
            protected StudentData doInBackground() throws Exception {
                String sql = "SELECT s.full_name, s.roll_number, u.username, u.user_id " +
                             "FROM students s " +
                             "JOIN users u ON s.user_id = u.user_id " +
                             "WHERE s.student_id = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, studentId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            StudentData data = new StudentData();
                            data.fullName = rs.getString("full_name");
                            data.rollNumber = rs.getString("roll_number");
                            data.username = rs.getString("username");
                            data.userId = rs.getInt("user_id");
                            return data;
                        } else {
                            throw new SQLException("Could not find student data.");
                        }
                    }
                }
            }

            @Override
            protected void done() {
                try {
                    StudentData data = get();
                    nameField.setText(data.fullName);
                    rollNumberField.setText(data.rollNumber);
                    usernameField.setText(data.username);
                    EditStudentDialog.this.userId = data.userId;
                    setControlsEnabled(true); // Re-enable controls
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(EditStudentDialog.this, "Error loading student data: " + ex.getMessage(),
                            "Load Error", JOptionPane.ERROR_MESSAGE);
                    dispose();
                }
            }
        };
        worker.execute();
    }

    private void saveChanges() {
        String fullName = nameField.getText();
        String rollNumber = rollNumberField.getText();
        String username = usernameField.getText();
        boolean changePassword = changePasswordCheckBox.isSelected();
        String password = new String(passwordField.getPassword());
        
        if (fullName.isEmpty() || rollNumber.isEmpty() || username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Name, Roll Number, and Username are required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (changePassword && password.isEmpty()) {
             JOptionPane.showMessageDialog(this, "Please enter a new password or uncheck the box.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        setControlsEnabled(false);

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                Connection conn = null;
                try {
                    conn = DatabaseConnector.getConnection();
                    conn.setAutoCommit(false); 

                    // 1. Update 'students' table
                    String sqlStudent = "UPDATE students SET full_name = ?, roll_number = ? WHERE student_id = ?";
                    try (PreparedStatement stmt = conn.prepareStatement(sqlStudent)) {
                        stmt.setString(1, fullName);
                        stmt.setString(2, rollNumber);
                        stmt.setInt(3, studentId);
                        stmt.executeUpdate();
                    }

                    // 2. Update 'users' table
                    String sqlUser = changePassword ? 
                        "UPDATE users SET username = ?, password = ? WHERE user_id = ?" : 
                        "UPDATE users SET username = ? WHERE user_id = ?";
                    try (PreparedStatement stmt = conn.prepareStatement(sqlUser)) {
                        stmt.setString(1, username);
                        if (changePassword) {
                            stmt.setString(2, password);
                            stmt.setInt(3, EditStudentDialog.this.userId);
                        } else {
                            stmt.setInt(2, EditStudentDialog.this.userId);
                        }
                        stmt.executeUpdate();
                    }
                    
                    conn.commit();
                    return null; // Success
                } catch (SQLException ex) {
                    if (conn != null) conn.rollback(); 
                    if (ex.getMessage().contains("Duplicate entry")) {
                        return "Error: A user with this username or roll number already exists.";
                    }
                    throw ex;
                } finally {
                     if (conn != null) {
                         conn.setAutoCommit(true);
                         conn.close();
                     }
                }
            }
            
            @Override
            protected void done() {
                try {
                    String errorMessage = get();
                    if (errorMessage == null) {
                        savedSuccessfully = true;
                        JOptionPane.showMessageDialog(EditStudentDialog.this, "Student updated successfully!");
                        dispose(); 
                    } else {
                        JOptionPane.showMessageDialog(EditStudentDialog.this, errorMessage, "Database Error", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(EditStudentDialog.this, "Database error: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setControlsEnabled(true);
                }
            }
        };
        worker.execute();
    }

    public boolean isSavedSuccessfully() {
        return savedSuccessfully;
    }
}