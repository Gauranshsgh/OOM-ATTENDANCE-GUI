import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ResetPasswordDialog extends JDialog {

    // GUI Components
    private JTextField usernameField;
    private JButton checkUserButton;
    private JLabel questionLabel;
    private JTextField answerField;
    private JPasswordField newPasswordField;
    private JButton resetButton;
    private JPanel resetPanel; // A panel to hide/show

    private String username; // To store the user

    public ResetPasswordDialog(Frame owner) {
        super(owner, "Reset Password", true); // Modal
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Username Check) ---
        JPanel userPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        userPanel.add(new JLabel("Enter Username:"));
        usernameField = new JTextField(15);
        userPanel.add(usernameField);
        checkUserButton = new JButton("Find User");
        userPanel.add(checkUserButton);
        add(userPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Reset Form) ---
        // This panel is hidden until a user is found
        resetPanel = new JPanel(new GridBagLayout());
        resetPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        questionLabel = new JLabel("Security Question will appear here...");
        questionLabel.setFont(new Font("Arial", Font.ITALIC, 12));
        resetPanel.add(questionLabel, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1;
        resetPanel.add(new JLabel("Your Answer:"), gbc);
        gbc.gridx = 1;
        answerField = new JTextField(20);
        resetPanel.add(answerField, gbc);
        
        gbc.gridx = 0; gbc.gridy = 2;
        resetPanel.add(new JLabel("New Password:"), gbc);
        gbc.gridx = 1;
        newPasswordField = new JPasswordField(20);
        resetPanel.add(newPasswordField, gbc);

        resetButton = new JButton("Reset Password");
        gbc.gridx = 1; gbc.gridy = 3; gbc.anchor = GridBagConstraints.EAST;
        resetPanel.add(resetButton, gbc);
        
        add(resetPanel, BorderLayout.CENTER);
        resetPanel.setVisible(false); // Hide it initially
        
        // --- 3. Listeners ---
        checkUserButton.addActionListener(e -> findUser());
        resetButton.addActionListener(e -> resetPassword());

        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Finds the user and displays their security question.
     */
    private void findUser() {
        this.username = usernameField.getText();
        if (this.username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a username.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String sql = "SELECT security_question FROM users WHERE username = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, this.username);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String question = rs.getString("security_question");
                    if (question == null || question.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "This user has no security question set.", "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    
                    // User found! Show the reset panel.
                    questionLabel.setText(question);
                    resetPanel.setVisible(true);
                    usernameField.setEnabled(false); // Lock username field
                    checkUserButton.setEnabled(false);
                    pack(); // Resize dialog
                    
                } else {
                    JOptionPane.showMessageDialog(this, "Username not found.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Verifies the answer and updates the password.
     */
    private void resetPassword() {
        String answer = answerField.getText();
        String newPassword = new String(newPasswordField.getPassword());

        if (answer.isEmpty() || newPassword.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill all fields.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 1. Check if the answer is correct and update password
        String sql = "UPDATE users SET password = ? WHERE username = ? AND security_answer = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, newPassword);
            stmt.setString(2, this.username);
            stmt.setString(3, answer);

            int rowsAffected = stmt.executeUpdate();
            
            if (rowsAffected > 0) {
                // SUCCESS!
                JOptionPane.showMessageDialog(this, "Password has been reset successfully!");
                dispose(); // Close the dialog
            } else {
                // FAILED!
                JOptionPane.showMessageDialog(this, "Security answer is incorrect.", "Error", JOptionPane.ERROR_MESSAGE);
            }
            
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}