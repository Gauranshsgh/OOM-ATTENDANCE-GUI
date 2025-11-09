import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// Import the JFreeChart classes
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;

public class StudentGraphPanel extends JPanel {

    private int studentUserId;

    public StudentGraphPanel(int userId) {
        this.studentUserId = userId;
        setLayout(new BorderLayout()); // Use BorderLayout to fill the panel

        // Create the chart and add it to this panel
        JPanel chartPanel = createChartPanel();
        add(chartPanel, BorderLayout.CENTER);
    }

    /**
     * Fetches data and creates the JFreeChart panel.
     */
    private JPanel createChartPanel() {
        // 1. Create a dataset
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        
        // 2. Fetch the data from the database
        String sql = "SELECT " +
                     "    sub.subject_name, " +
                     "    COUNT(a.attendance_id) AS total_classes, " +
                     "    SUM(CASE WHEN a.status = 'Present' THEN 1 ELSE 0 END) AS present_classes " +
                     "FROM attendance a " +
                     "JOIN subjects sub ON a.subject_id = sub.subject_id " +
                     "JOIN students s ON a.student_id = s.student_id " +
                     "WHERE s.user_id = ? " +
                     "GROUP BY sub.subject_name";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            try (ResultSet rs = stmt.executeQuery()) {
                
                while (rs.next()) {
                    String subject = rs.getString("subject_name");
                    int total = rs.getInt("total_classes");
                    int present = rs.getInt("present_classes");
                    
                    double percentage = (total == 0) ? 0 : ((double) present / total) * 100.0;
                    
                    dataset.addValue(percentage, "Attendance", subject);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            
            // --- THIS IS THE FIRST FIX ---
            // Create the panel first
            JPanel errorPanel = new JPanel(new FlowLayout());
            // Then add the label
            errorPanel.add(new JLabel("Error loading chart data: " + ex.getMessage()));
            // Then return the panel
            return errorPanel;
            // -----------------------------
        }

        // 3. Check if any data was found
        if (dataset.getColumnCount() == 0) {
            
            // --- THIS IS THE SECOND FIX ---
            // Create the panel first
            JPanel noDataPanel = new JPanel(new FlowLayout());
            // Then add the label (with correct syntax)
            noDataPanel.add(new JLabel("No attendance data found to display."));
            // Then return the panel
            return noDataPanel;
            // ------------------------------
        }

        // 4. Create the bar chart
        JFreeChart barChart = ChartFactory.createBarChart(
            "My Attendance Percentage", // Chart Title
            "Subject",                  // X-Axis Label
            "Attendance (%)",           // Y-Axis Label
            dataset,
            PlotOrientation.VERTICAL,
            true,  // Include legend
            true,  // Enable tooltips
            false  // No URLs
        );

        // 5. Create a ChartPanel to display the chart
        return new ChartPanel(barChart);
    }
}