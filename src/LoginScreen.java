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
        setSize(400, 250); // Set window size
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
        String[] roles = {"Student", "Teacher"};
        roleComboBox = new JComboBox<>(roles);
        add(roleComboBox, gbc);

        // --- 4. Login Button ---
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2; // Make button span two columns
        gbc.anchor = GridBagConstraints.CENTER; // Center the button
        loginButton = new JButton("Login");
        add(loginButton, gbc);

        // --- Add Action Listener to the button ---
        loginButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // This calls our login logic method
                handleLogin();
            }
        });
    }

    /**
     * Handles the login logic when the button is pressed.
     */
    private void handleLogin() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        String role = (String) roleComboBox.getSelectedItem();

        // Use try-with-resources to automatically close the connection and statement
        String sql = "SELECT * FROM users WHERE username = ? AND password = ? AND user_type = ?";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            // Set the parameters safely to prevent SQL injection
            stmt.setString(1, username);
            stmt.setString(2, password);
            stmt.setString(3, role);

            // Execute the query
            try (ResultSet rs = stmt.executeQuery()) {
                
                if (rs.next()) {
                    // --- LOGIN SUCCESSFUL ---
                    
                    // Get the logged-in user's ID
                    int loggedInUserId = rs.getInt("user_id"); 
                    
                    JOptionPane.showMessageDialog(this, "Login Successful!");
                    
                    // Open the correct dashboard, passing the user's ID
                    if (role.equals("Teacher")) {
                        // We pass the ID here for future use (e.g., messaging)
                        new TeacherDashboard(loggedInUserId).setVisible(true);
                    } else if (role.equals("Student")) {
                        // This is essential for the student dashboard
                        new StudentDashboard(loggedInUserId).setVisible(true);
                    }
                    
                    // Close this login window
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