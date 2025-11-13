import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ResetPasswordDialog extends JDialog {

    private JTextField usernameField;
    private JButton checkUserButton;
    private JLabel questionLabel;
    private JTextField answerField;
    private JPasswordField newPasswordField;
    private JButton resetButton;
    private JPanel userPanel, resetPanel;

    private String username;

    public ResetPasswordDialog(Frame owner) {
        super(owner, "Reset Password", true); 
        setLayout(new BorderLayout(10, 10));

        userPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        userPanel.add(new JLabel("Enter Username:"));
        usernameField = new JTextField(15);
        userPanel.add(usernameField);
        checkUserButton = new JButton("Find User");
        userPanel.add(checkUserButton);
        add(userPanel, BorderLayout.NORTH);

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
        gbc.gridx = 1; answerField = new JTextField(20); resetPanel.add(answerField, gbc);
        gbc.gridx = 0; gbc.gridy = 2;
        resetPanel.add(new JLabel("New Password:"), gbc);
        gbc.gridx = 1; newPasswordField = new JPasswordField(20); resetPanel.add(newPasswordField, gbc);
        resetButton = new JButton("Reset Password");
        gbc.gridx = 1; gbc.gridy = 3; gbc.anchor = GridBagConstraints.EAST;
        resetPanel.add(resetButton, gbc);
        
        add(resetPanel, BorderLayout.CENTER);
        resetPanel.setVisible(false); 
        
        checkUserButton.addActionListener(e -> findUser());
        resetButton.addActionListener(e -> resetPassword());

        pack();
        setLocationRelativeTo(owner);
    }

    private void findUser() {
        this.username = usernameField.getText();
        if (this.username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a username.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        checkUserButton.setEnabled(false);

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                String sql = "SELECT security_question FROM users WHERE username = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, username);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            return rs.getString("security_question");
                        } else {
                            return null; // User not found
                        }
                    }
                }
            }

            @Override
            protected void done() {
                try {
                    String question = get();
                    if (question == null) {
                        JOptionPane.showMessageDialog(ResetPasswordDialog.this, "Username not found.", "Error", JOptionPane.ERROR_MESSAGE);
                        checkUserButton.setEnabled(true);
                    } else if (question.isEmpty()) {
                        JOptionPane.showMessageDialog(ResetPasswordDialog.this, "This user has no security question set.", "Error", JOptionPane.ERROR_MESSAGE);
                        checkUserButton.setEnabled(true);
                    } else {
                        // User found!
                        questionLabel.setText(question);
                        resetPanel.setVisible(true);
                        usernameField.setEnabled(false);
                        pack();
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(ResetPasswordDialog.this, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                    checkUserButton.setEnabled(true);
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }

    private void resetPassword() {
        String answer = answerField.getText();
        String newPassword = new String(newPasswordField.getPassword());

        if (answer.isEmpty() || newPassword.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill all fields.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        resetButton.setEnabled(false);

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "UPDATE users SET password = ? WHERE username = ? AND security_answer = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, newPassword);
                    stmt.setString(2, username);
                    stmt.setString(3, answer);
                    int rowsAffected = stmt.executeUpdate();
                    return rowsAffected > 0;
                }
            }

            @Override
            protected void done() {
                try {
                    boolean success = get();
                    if (success) {
                        JOptionPane.showMessageDialog(ResetPasswordDialog.this, "Password has been reset successfully!");
                        dispose(); 
                    } else {
                        JOptionPane.showMessageDialog(ResetPasswordDialog.this, "Security answer is incorrect.", "Error", JOptionPane.ERROR_MESSAGE);
                        resetButton.setEnabled(true);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(ResetPasswordDialog.this, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                    resetButton.setEnabled(true);
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }
}