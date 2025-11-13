import javax.swing.*;
import java.awt.*;
import java.sql.*;

public class AddStudentDialog extends JDialog {

    private JTextField nameField, rollNumberField, usernameField, answerField;
    private JPasswordField passwordField;
    private JComboBox<String> questionComboBox;
    private JButton saveButton, cancelButton;

    private int sectionId;
    private boolean savedSuccessfully = false;

    public AddStudentDialog(Frame owner, int sectionId) {
        super(owner, "Add New Student", true); 
        this.sectionId = sectionId;
        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // --- Form Fields ---
        gbc.gridx = 0; gbc.gridy = 0; add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1; nameField = new JTextField(20); add(nameField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; add(new JLabel("Roll Number:"), gbc);
        gbc.gridx = 1; rollNumberField = new JTextField(20); add(rollNumberField, gbc);

        gbc.gridx = 0; gbc.gridy = 2; add(new JLabel("Username (for login):"), gbc);
        gbc.gridx = 1; usernameField = new JTextField(20); add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 3; add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; passwordField = new JPasswordField(20); add(passwordField, gbc);

        gbc.gridx = 0; gbc.gridy = 4; add(new JLabel("Security Question:"), gbc);
        gbc.gridx = 1;
        String[] questions = {"What is your favorite color?", "What is your mother's maiden name?", "What city were you born in?"};
        questionComboBox = new JComboBox<>(questions); add(questionComboBox, gbc);

        gbc.gridx = 0; gbc.gridy = 5; add(new JLabel("Security Answer:"), gbc);
        gbc.gridx = 1; answerField = new JTextField(20); add(answerField, gbc);

        // --- Buttons ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveButton = new JButton("Save");
        cancelButton = new JButton("Cancel");
        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);

        gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 2;
        add(buttonPanel, gbc);

        saveButton.addActionListener(e -> saveStudent());
        cancelButton.addActionListener(e -> dispose()); 

        pack(); 
        setLocationRelativeTo(owner);
    }

    private void saveStudent() {
        String fullName = nameField.getText();
        String rollNumber = rollNumberField.getText();
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        String question = (String) questionComboBox.getSelectedItem();
        String answer = answerField.getText();

        if (fullName.isEmpty() || rollNumber.isEmpty() || username.isEmpty() || password.isEmpty() || answer.isEmpty()) {
            JOptionPane.showMessageDialog(this, "All fields are required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Disable UI
        setControlsEnabled(false);

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                Connection conn = null;
                String sqlUser = "INSERT INTO users (username, password, user_type, security_question, security_answer) VALUES (?, ?, 'Student', ?, ?)";
                String sqlStudent = "INSERT INTO students (user_id, full_name, roll_number, section_id) VALUES (?, ?, ?, ?)";

                try {
                    conn = DatabaseConnector.getConnection();
                    conn.setAutoCommit(false); 

                    try (PreparedStatement stmtUser = conn.prepareStatement(sqlUser, Statement.RETURN_GENERATED_KEYS);
                         PreparedStatement stmtStudent = conn.prepareStatement(sqlStudent)) {
                        
                        stmtUser.setString(1, username);
                        stmtUser.setString(2, password);
                        stmtUser.setString(3, question);
                        stmtUser.setString(4, answer);
                        stmtUser.executeUpdate();

                        int newUserId;
                        try (ResultSet generatedKeys = stmtUser.getGeneratedKeys()) {
                            if (generatedKeys.next()) {
                                newUserId = generatedKeys.getInt(1);
                            } else {
                                throw new SQLException("Failed to create user, no ID obtained.");
                            }
                        }

                        stmtStudent.setInt(1, newUserId);
                        stmtStudent.setString(2, fullName);
                        stmtStudent.setString(3, rollNumber);
                        stmtStudent.setInt(4, sectionId);
                        stmtStudent.executeUpdate();
                    }
                    conn.commit(); 
                    return null; // Success
                } catch (SQLException ex) {
                    if (conn != null) conn.rollback();
                    // Check for common errors
                    if (ex.getMessage().contains("Duplicate entry") && ex.getMessage().contains("username")) {
                        return "Error: This username already exists.";
                    } else if (ex.getMessage().contains("Duplicate entry") && ex.getMessage().contains("roll_number")) {
                        return "Error: This Roll Number already exists in this section.";
                    }
                    throw ex; // Re-throw other errors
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
                        JOptionPane.showMessageDialog(AddStudentDialog.this, "Student added successfully!");
                        dispose(); // Close dialog
                    } else {
                        JOptionPane.showMessageDialog(AddStudentDialog.this, errorMessage, "Database Error", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(AddStudentDialog.this, "Database error: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setControlsEnabled(true);
                }
            }
        };
        worker.execute();
    }
    
    private void setControlsEnabled(boolean enabled) {
        saveButton.setEnabled(enabled);
        cancelButton.setEnabled(enabled);
        nameField.setEnabled(enabled);
        rollNumberField.setEnabled(enabled);
        usernameField.setEnabled(enabled);
        passwordField.setEnabled(enabled);
        questionComboBox.setEnabled(enabled);
        answerField.setEnabled(enabled);
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    public boolean isSavedSuccessfully() {
        return savedSuccessfully;
    }
}