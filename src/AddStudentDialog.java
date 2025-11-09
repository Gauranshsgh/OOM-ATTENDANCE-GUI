import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.*;

/**
 * A modal JDialog to add a new student.
 * It performs a database transaction to create both a 'user' login
 * and a 'student' profile.
 */
public class AddStudentDialog extends JDialog {

    // GUI Components
    private JTextField nameField;
    private JTextField rollNumberField;
    private JTextField usernameField;
    private JPasswordField passwordField;
    
    // --- NEW FIELDS ADDED ---
    private JComboBox<String> questionComboBox;
    private JTextField answerField;
    // --- END OF NEW FIELDS ---
    
    private JButton saveButton;
    private JButton cancelButton;

    // Data
    private int sectionId;
    private boolean savedSuccessfully = false;

    public AddStudentDialog(Frame owner, int sectionId) {
        super(owner, "Add New Student", true); // 'true' makes it modal
        this.sectionId = sectionId;

        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // --- Form Fields ---
        gbc.gridx = 0;
        gbc.gridy = 0;
        add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1;
        nameField = new JTextField(20);
        add(nameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        add(new JLabel("Roll Number:"), gbc);
        gbc.gridx = 1;
        rollNumberField = new JTextField(20);
        add(rollNumberField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        add(new JLabel("Username (for login):"), gbc);
        gbc.gridx = 1;
        usernameField = new JTextField(20);
        add(usernameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 3;
        add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        passwordField = new JPasswordField(20);
        add(passwordField, gbc);

        // --- NEW SECTION FOR SECURITY QUESTION ---
        gbc.gridx = 0;
        gbc.gridy = 4;
        add(new JLabel("Security Question:"), gbc);
        gbc.gridx = 1;
        String[] questions = {
            "What is your favorite color?", 
            "What is your mother's maiden name?", 
            "What city were you born in?"
        };
        questionComboBox = new JComboBox<>(questions);
        add(questionComboBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = 5;
        add(new JLabel("Security Answer:"), gbc);
        gbc.gridx = 1;
        answerField = new JTextField(20);
        add(answerField, gbc);
        // --- END OF NEW SECTION ---

        // --- Buttons ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveButton = new JButton("Save");
        cancelButton = new JButton("Cancel");
        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);

        gbc.gridx = 0;
        gbc.gridy = 6; // <-- UPDATED from 4 to 6
        gbc.gridwidth = 2;
        add(buttonPanel, gbc);

        // --- Action Listeners ---
        saveButton.addActionListener(e -> saveStudent());
        cancelButton.addActionListener(e -> dispose()); // Just close the dialog

        pack(); // Size the dialog to fit its components
        setLocationRelativeTo(owner); // Center it on the parent window
    }

    private void saveStudent() {
        String fullName = nameField.getText();
        String rollNumber = rollNumberField.getText();
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        
        // --- NEW VARIABLES ADDED ---
        String question = (String) questionComboBox.getSelectedItem();
        String answer = answerField.getText();
        // ---

        // --- VALIDATION UPDATED ---
        if (fullName.isEmpty() || rollNumber.isEmpty() || username.isEmpty() || password.isEmpty() || answer.isEmpty()) {
            JOptionPane.showMessageDialog(this, "All fields are required.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // --- Database Transaction ---
        Connection conn = null;
        PreparedStatement stmtUser = null;
        PreparedStatement stmtStudent = null;
        ResultSet generatedKeys = null;

        // --- SQL QUERY UPDATED ---
        String sqlUser = "INSERT INTO users (username, password, user_type, security_question, security_answer) VALUES (?, ?, 'Student', ?, ?)";
        String sqlStudent = "INSERT INTO students (user_id, full_name, roll_number, section_id) VALUES (?, ?, ?, ?)";

        try {
            conn = DatabaseConnector.getConnection();
            conn.setAutoCommit(false); // Start transaction

            // 1. Insert into 'users' table
            stmtUser = conn.prepareStatement(sqlUser, Statement.RETURN_GENERATED_KEYS);
            stmtUser.setString(1, username);
            stmtUser.setString(2, password);
            // --- NEW PARAMETERS ADDED ---
            stmtUser.setString(3, question);
            stmtUser.setString(4, answer);
            // ---
            stmtUser.executeUpdate();

            // 2. Get the new user_id that was generated
            generatedKeys = stmtUser.getGeneratedKeys();
            int newUserId;
            if (generatedKeys.next()) {
                newUserId = generatedKeys.getInt(1);
            } else {
                throw new SQLException("Failed to create user, no ID obtained.");
            }

            // 3. Insert into 'students' table
            stmtStudent = conn.prepareStatement(sqlStudent);
            stmtStudent.setInt(1, newUserId);
            stmtStudent.setString(2, fullName);
            stmtStudent.setString(3, rollNumber);
            stmtStudent.setInt(4, this.sectionId);
            stmtStudent.executeUpdate();

            // 4. If both are successful, commit the transaction
            conn.commit();
            savedSuccessfully = true;
            JOptionPane.showMessageDialog(this, "Student added successfully!");
            dispose(); // Close the dialog

        } catch (SQLException ex) {
            // If anything fails, roll back
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException e) {
                e.printStackTrace();
            }
            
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
            // Clean up resources
            try {
                if (generatedKeys != null) generatedKeys.close();
                if (stmtUser != null) stmtUser.close();
                if (stmtStudent != null) stmtStudent.close();
                if (conn != null) {
                    conn.setAutoCommit(true);
                    conn.close();
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * Lets the parent panel know if it needs to refresh the table.
     */
    public boolean isSavedSuccessfully() {
        return savedSuccessfully;
    }
}