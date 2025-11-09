import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class LoginScreen extends JFrame {

    // GUI Components
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JComboBox<String> roleComboBox;
    private JButton loginButton;

    public LoginScreen() {
        // --- Frame Setup ---
        setTitle("Smart Attendance Login");
        // --- CHANGED SIZE TO FIT NEW BUTTON ---
        setSize(400, 300); // Set window size
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // Close app on 'X'
        setLocationRelativeTo(null); // Center the window
        setLayout(new GridBagLayout()); // Use GridBagLayout for flexibility
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10); // Padding between components
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // --- 1. Username ---
        gbc.gridx = 0;
        gbc.gridy = 0;
        add(new JLabel("Username:"), gbc);

        gbc.gridx = 1;
        gbc.gridy = 0;
        usernameField = new JTextField(15);
        add(usernameField, gbc);

        // --- 2. Password ---
        gbc.gridx = 0;
        gbc.gridy = 1;
        add(new JLabel("Password:"), gbc);

        gbc.gridx = 1;
        gbc.gridy = 1;
        passwordField = new JPasswordField(15);
        add(passwordField, gbc);

        // --- 3. Role ---
        gbc.gridx = 0;
        gbc.gridy = 2;
        add(new JLabel("Role:"), gbc);

        gbc.gridx = 1;
        gbc.gridy = 2;
        String[] roles = {"Student", "Teacher", "Admin"};
        roleComboBox = new JComboBox<>(roles);
        add(roleComboBox, gbc);

        // --- 4. Login Button ---
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2; // Make button span two columns
        gbc.anchor = GridBagConstraints.CENTER; // Center the button
        loginButton = new JButton("Login");
        add(loginButton, gbc);

        // --- 5. "FORGOT PASSWORD" BUTTON (NEW) ---
        gbc.gridx = 0;
        gbc.gridy = 4; // The next row
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.NONE; // Don't stretch this button
        gbc.insets = new Insets(0, 10, 10, 10); // Less top padding
        
        JButton forgotButton = new JButton("Forgot Password?");
        forgotButton.setBorderPainted(false); // Make it look like a link
        forgotButton.setContentAreaFilled(false);
        forgotButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        add(forgotButton, gbc);
        // --- END OF NEW SECTION ---


        // --- Add Action Listener to the login button ---
        loginButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // This calls our login logic method
                handleLogin();
            }
        });

        // --- ADD LISTENER FOR FORGOT BUTTON (NEW) ---
        forgotButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openResetPasswordDialog();
            }
        });
        // --- END OF NEW LISTENER ---
    }

    /**
     * Handles the login logic when the button is pressed.
     */
    private void handleLogin() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        String role = (String) roleComboBox.getSelectedItem();

        // --- NEW ADMIN LOGIN LOGIC ---
        if (role.equals("Admin")) {
            // We use hard-coded credentials for the admin
            if (username.equals("admin") && password.equals("admin123")) {
                JOptionPane.showMessageDialog(this, "Admin Login Successful!");
                
                // Open the new Admin Dashboard
                new AdminDashboard().setVisible(true);
                
                // Close this login window
                this.dispose();
            } else {
                // Admin login failed
                JOptionPane.showMessageDialog(this,
                        "Invalid Admin Username or Password.",
                        "Login Error",
                        JOptionPane.ERROR_MESSAGE);
            }
            return; // Stop the method here
        }
        // --- END OF NEW ADMIN LOGIC ---

        // (This is your existing logic for Student/Teacher)
        String sql = "SELECT * FROM users WHERE username = ? AND password = ? AND user_type = ?";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, username);
            stmt.setString(2, password);
            stmt.setString(3, role);

            try (ResultSet rs = stmt.executeQuery()) {
                
                if (rs.next()) {
                    // --- LOGIN SUCCESSFUL ---
                    int loggedInUserId = rs.getInt("user_id"); 
                    JOptionPane.showMessageDialog(this, "Login Successful!");
                    
                    if (role.equals("Teacher")) {
                        new TeacherDashboard(loggedInUserId).setVisible(true);
                    } else if (role.equals("Student")) {
                        new StudentDashboard(loggedInUserId).setVisible(true);
                    }
                    
                    this.dispose();

                } else {
                    // --- LOGIN FAILED ---
                    JOptionPane.showMessageDialog(this,
                            "Invalid Username, Password, or Role.",
                            "Login Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Database error: " + ex.getMessage(),
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    // --- NEW METHOD TO OPEN DIALOG ---
    /**
     * Opens the password reset dialog.
     */
    private void openResetPasswordDialog() {
        // 'this' refers to the LoginScreen JFrame, which is the parent window
        ResetPasswordDialog dialog = new ResetPasswordDialog(this);
        dialog.setVisible(true); // This blocks until the dialog is closed
    }
    // --- END OF NEW METHOD ---

    /**
     * Main method to run the application.
     */
    public static void main(String[] args) {
        // Run the GUI on the Event Dispatch Thread (EDT)
        // This is the standard best practice for Swing
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new LoginScreen().setVisible(true);
            }
        });
    }
}