import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class LoginScreen extends JFrame {

    private JTextField usernameField;
    private JPasswordField passwordField;
    private JComboBox<String> roleComboBox;
    private JButton loginButton;

    public LoginScreen() {
        setTitle("Smart Attendance Login");
        setSize(400, 300); 
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null); 
        setLayout(new GridBagLayout()); 
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10); 
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // ... (Username, Password, Role components are the same) ...
        
        // --- 1. Username ---
        gbc.gridx = 0; gbc.gridy = 0;
        add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; gbc.gridy = 0;
        usernameField = new JTextField(15);
        add(usernameField, gbc);

        // --- 2. Password ---
        gbc.gridx = 0; gbc.gridy = 1;
        add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; gbc.gridy = 1;
        passwordField = new JPasswordField(15);
        add(passwordField, gbc);

        // --- 3. Role ---
        gbc.gridx = 0; gbc.gridy = 2;
        add(new JLabel("Role:"), gbc);
        gbc.gridx = 1; gbc.gridy = 2;
        String[] roles = {"Student", "Teacher", "Admin"};
        roleComboBox = new JComboBox<>(roles);
        add(roleComboBox, gbc);

        // --- 4. Login Button ---
        gbc.gridx = 0; gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER; 
        loginButton = new JButton("Login");
        add(loginButton, gbc);

        // --- 5. "Forgot Password" Button ---
        gbc.gridx = 0; gbc.gridy = 4;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.NONE; 
        gbc.insets = new Insets(0, 10, 10, 10);
        
        JButton forgotButton = new JButton("Forgot Password?");
        forgotButton.setBorderPainted(false); 
        forgotButton.setContentAreaFilled(false);
        forgotButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        add(forgotButton, gbc);

        // --- Action Listeners ---
        loginButton.addActionListener(e -> handleLogin()); // UPDATED - now calls new method
        forgotButton.addActionListener(e -> openResetPasswordDialog());
    }

    /**
     * Handles the login logic when the button is pressed.
     * This now uses a SwingWorker to prevent UI freeze.
     */
    private void handleLogin() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        String role = (String) roleComboBox.getSelectedItem();

        // --- 1. Disable UI and show loading cursor ---
        loginButton.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        // --- 2. Create the SwingWorker ---
        SwingWorker<LoginResult, Void> worker = new SwingWorker<>() {
            
            @Override
            protected LoginResult doInBackground() throws Exception {
                // This runs on a BACKGROUND thread
                
                // --- ADMIN LOGIN LOGIC ---
                if (role.equals("Admin")) {
                    if (username.equals("admin") && password.equals("admin123")) {
                        return new LoginResult(true, 0, role); // Admin success
                    } else {
                        return new LoginResult(false, "Invalid Admin Username or Password.");
                    }
                }

                // --- STUDENT/TEACHER LOGIN LOGIC ---
                String sql = "SELECT * FROM users WHERE username = ? AND password = ? AND user_type = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {

                    stmt.setString(1, username);
                    stmt.setString(2, password);
                    stmt.setString(3, role);

                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            int loggedInUserId = rs.getInt("user_id");
                            return new LoginResult(true, loggedInUserId, role); // DB user success
                        } else {
                            return new LoginResult(false, "Invalid Username, Password, or Role.");
                        }
                    }
                } catch (SQLException ex) {
                    ex.printStackTrace();
                    return new LoginResult(false, "Database error: " + ex.getMessage());
                }
            }

            @Override
            protected void done() {
                // --- 3. This runs on the UI thread when doInBackground is finished ---
                loginButton.setEnabled(true);
                setCursor(Cursor.getDefaultCursor());

                try {
                    LoginResult result = get(); // Get the result
                    
                    if (result.isSuccess()) {
                        // --- LOGIN SUCCESSFUL ---
                        JOptionPane.showMessageDialog(LoginScreen.this, "Login Successful!");
                        
                        if (result.getRole().equals("Teacher")) {
                            new TeacherDashboard(result.getUserId()).setVisible(true);
                        } else if (result.getRole().equals("Student")) {
                            new StudentDashboard(result.getUserId()).setVisible(true);
                        } else if (result.getRole().equals("Admin")) {
                            new AdminDashboard().setVisible(true);
                        }
                        
                        LoginScreen.this.dispose(); // Close login window

                    } else {
                        // --- LOGIN FAILED ---
                        JOptionPane.showMessageDialog(LoginScreen.this,
                                result.getErrorMessage(),
                                "Login Error",
                                JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(LoginScreen.this,
                            "An unexpected error occurred: " + ex.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };

        // --- 4. Start the worker ---
        worker.execute();
    }

    /**
     * Opens the password reset dialog.
     */
    private void openResetPasswordDialog() {
        ResetPasswordDialog dialog = new ResetPasswordDialog(this);
        dialog.setVisible(true);
    }
    
    /**
     * Helper class to store the result of the login worker.
     */
    private static class LoginResult {
        private boolean success;
        private int userId;
        private String role;
        private String errorMessage;

        // Constructor for success
        public LoginResult(boolean success, int userId, String role) {
            this.success = success;
            this.userId = userId;
            this.role = role;
        }

        // Constructor for failure
        public LoginResult(boolean success, String errorMessage) {
            this.success = success;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() { return success; }
        public int getUserId() { return userId; }
        public String getRole() { return role; }
        public String getErrorMessage() { return errorMessage; }
    }


    /**
     * Main method to run the application.
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginScreen().setVisible(true));
    }
}