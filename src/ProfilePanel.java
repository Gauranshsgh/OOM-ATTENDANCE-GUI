import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ProfilePanel extends JPanel {

    private int studentUserId;
    private JLabel nameDataLabel, rollDataLabel, sectionDataLabel;

    // Helper class to store loaded data
    private static class ProfileData {
        String name, roll, section;
    }

    public ProfilePanel(int userId) {
        this.studentUserId = userId;
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20)); 
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST; 
        
        Font titleFont = new Font("Arial", Font.BOLD, 16);
        Font dataFont = new Font("Arial", Font.PLAIN, 16);

        // ... (Label setup is the same) ...
        gbc.gridx = 0; gbc.gridy = 0;
        JLabel nameTitleLabel = new JLabel("Full Name:");
        nameTitleLabel.setFont(titleFont);
        add(nameTitleLabel, gbc);
        gbc.gridx = 1;
        nameDataLabel = new JLabel("Loading...");
        nameDataLabel.setFont(dataFont);
        add(nameDataLabel, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        JLabel rollTitleLabel = new JLabel("Roll Number:");
        rollTitleLabel.setFont(titleFont);
        add(rollTitleLabel, gbc);
        gbc.gridx = 1;
        rollDataLabel = new JLabel("Loading...");
        rollDataLabel.setFont(dataFont);
        add(rollDataLabel, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        JLabel sectionTitleLabel = new JLabel("Section:");
        sectionTitleLabel.setFont(titleFont);
        add(sectionTitleLabel, gbc);
        gbc.gridx = 1;
        sectionDataLabel = new JLabel("Loading...");
        sectionDataLabel.setFont(dataFont);
        add(sectionDataLabel, gbc);

        loadProfileData(); // Now a SwingWorker
    }

    private void loadProfileData() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<ProfileData, Void> worker = new SwingWorker<>() {
            @Override
            protected ProfileData doInBackground() throws Exception {
                String sql = "SELECT s.full_name, s.roll_number, sec.section_name " +
                             "FROM students s " +
                             "JOIN sections sec ON s.section_id = sec.section_id " +
                             "WHERE s.user_id = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, studentUserId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            ProfileData data = new ProfileData();
                            data.name = rs.getString("full_name");
                            data.roll = rs.getString("roll_number");
                            data.section = rs.getString("section_name");
                            return data;
                        } else {
                            throw new SQLException("Profile not found.");
                        }
                    }
                }
            }

            @Override
            protected void done() {
                try {
                    ProfileData data = get();
                    nameDataLabel.setText(data.name);
                    rollDataLabel.setText(data.roll);
                    sectionDataLabel.setText(data.section);
                } catch (Exception ex) {
                    ex.printStackTrace();
                    nameDataLabel.setText("Error loading profile.");
                    rollDataLabel.setText("-");
                    sectionDataLabel.setText("-");
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }
}