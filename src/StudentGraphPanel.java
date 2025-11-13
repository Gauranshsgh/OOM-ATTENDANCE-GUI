import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;

public class StudentGraphPanel extends JPanel {

    private int studentUserId;

    public StudentGraphPanel(int userId) {
        this.studentUserId = userId;
        setLayout(new BorderLayout()); 
        
        // Show loading message
        JLabel loadingLabel = new JLabel("Loading chart data...", SwingConstants.CENTER);
        loadingLabel.setFont(new Font("Arial", Font.ITALIC, 16));
        add(loadingLabel, BorderLayout.CENTER);

        createChartPanel(); // This will create and swap the panel
    }

    private void createChartPanel() {
        SwingWorker<JPanel, Void> worker = new SwingWorker<>() {
            @Override
            protected JPanel doInBackground() throws Exception {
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
                }
                
                // 3. Check if any data was found
                if (dataset.getColumnCount() == 0) {
                    JPanel noDataPanel = new JPanel(new FlowLayout());
                    noDataPanel.add(new JLabel("No attendance data found to display."));
                    return noDataPanel;
                }

                // 4. Create the bar chart
                JFreeChart barChart = ChartFactory.createBarChart(
                    "My Attendance Percentage", "Subject", "Attendance (%)",
                    dataset, PlotOrientation.VERTICAL, true, true, false
                );
                
                return new ChartPanel(barChart);
            }

            @Override
            protected void done() {
                try {
                    JPanel resultPanel = get();
                    // Swap the "Loading..." label with the new panel
                    StudentGraphPanel.this.removeAll();
                    StudentGraphPanel.this.add(resultPanel, BorderLayout.CENTER);
                    StudentGraphPanel.this.revalidate();
                    StudentGraphPanel.this.repaint();
                } catch (Exception ex) {
                    ex.printStackTrace();
                    StudentGraphPanel.this.removeAll();
                    StudentGraphPanel.this.add(new JLabel("Error loading chart data: " + ex.getMessage()), BorderLayout.CENTER);
                }
            }
        };
        worker.execute();
    }
}