import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * A utility class to manage the database connection.
 * We only need one connection method that the whole app can share.
 */
public class DatabaseConnector {

    // Update these with your local MySQL database details
    private static final String DB_URL = "jdbc:mysql://localhost:3306/smart_attendance";
    private static final String USER = "root";       // Your MySQL username
    private static final String PASS = "Gaur . 123"; // Your MySQL password

    /**
     * Attempts to establish a connection to the database.
     *
     * @return A Connection object.
     * @throws SQLException if a database access error occurs.
     */
    public static Connection getConnection() throws SQLException {
        try {
            // 1. Load the JDBC driver
            Class.forName("com.mysql.cj.jdbc.Driver");
            
            // 2. Return the connection
            return DriverManager.getConnection(DB_URL, USER, PASS);
            
        } catch (ClassNotFoundException e) {
            // This error happens if you forgot to add the .jar file
            System.err.println("MySQL JDBC Driver not found. Did you add the .jar to your build path?");
            throw new SQLException("JDBC Driver not found", e);
        }
    }

    // You can add a main method to test the connection
    public static void main(String[] args) {
        try (Connection conn = getConnection()) {
            if (conn != null) {
                System.out.println("Database connection successful!");
            } else {
                System.out.println("Failed to make connection.");
            }
        } catch (SQLException e) {
            System.err.println("Database connection failed:");
            e.printStackTrace();
        }
    }
}