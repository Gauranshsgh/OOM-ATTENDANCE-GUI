import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ProfilePanel extends JPanel {

    private int studentUserId;
    
    // Labels to display the data
    private JLabel nameDataLabel;
    private JLabel rollDataLabel;
    private JLabel sectionDataLabel;

    public ProfilePanel(int userId) {
        this.studentUserId = userId;

        // Use GridBagLayout for a clean form-like layout
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20)); // Add padding
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST; // Align labels to the left
        
        Font titleFont = new Font("Arial", Font.BOLD, 16);
        Font dataFont = new Font("Arial", Font.PLAIN, 16);

        // --- Row 1: Full Name ---
        gbc.gridx = 0;
        gbc.gridy = 0;
        JLabel nameTitleLabel = new JLabel("Full Name:");
        nameTitleLabel.setFont(titleFont);
        add(nameTitleLabel, gbc);

        gbc.gridx = 1;
        nameDataLabel = new JLabel("Loading...");
        nameDataLabel.setFont(dataFont);
        add(nameDataLabel, gbc);

        // --- Row 2: Roll Number ---
        gbc.gridx = 0;
        gbc.gridy = 1;
        JLabel rollTitleLabel = new JLabel("Roll Number:");
        rollTitleLabel.setFont(titleFont);
        add(rollTitleLabel, gbc);

        gbc.gridx = 1;
        rollDataLabel = new JLabel("Loading...");
        rollDataLabel.setFont(dataFont);
        add(rollDataLabel, gbc);

        // --- Row 3: Section ---
        gbc.gridx = 0;
        gbc.gridy = 2;
        JLabel sectionTitleLabel = new JLabel("Section:");
        sectionTitleLabel.setFont(titleFont);
        add(sectionTitleLabel, gbc);

        gbc.gridx = 1;
        sectionDataLabel = new JLabel("Loading...");
        sectionDataLabel.setFont(dataFont);
        add(sectionDataLabel, gbc);

        // Load the data
        loadProfileData();
    }

    private void loadProfileData() {
        // This query gets the student's info and their section's name
        String sql = "SELECT s.full_name, s.roll_number, sec.section_name " +
                     "FROM students s " +
                     "JOIN sections sec ON s.section_id = sec.section_id " +
                     "WHERE s.user_id = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    // Set the data on the labels
                    nameDataLabel.setText(rs.getString("full_name"));
                    rollDataLabel.setText(rs.getString("roll_number"));
                    sectionDataLabel.setText(rs.getString("section_name"));
                } else {
                    nameDataLabel.setText("Error: Profile not found.");
                    rollDataLabel.setText("-");
                    sectionDataLabel.setText("-");
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            nameDataLabel.setText("Error connecting to database.");
        }
    }
}