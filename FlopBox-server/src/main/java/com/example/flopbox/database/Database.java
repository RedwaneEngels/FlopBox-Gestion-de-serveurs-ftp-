package com.example.flopbox.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.example.flopbox.utils.Utils;

public class Database {
	
	private static final String URL = "jdbc:sqlite:data/database.db";
	private static Connection connection;
	private static Database instance; 
	
	private Database() throws SQLException {
		this.initDatabase();
	}
	
	private void initDatabase() throws SQLException {
		connection = DriverManager.getConnection(URL);
			try (Statement stmt = connection.createStatement()){
			stmt.execute(this.getRequestTableUserCreation());
			stmt.execute(this.getRequestTableFTPCreation());
			stmt.execute(this.getRequestTableUserFTPCreation());
			stmt.execute(this.getRequestTriggerCheckUsernameExisting());
			System.out.println("Database initialized");
		}
		
	}
	
    public static synchronized Database getInstance() {
    	try {
        	if (instance == null) {
            instance = new Database();
        }
        } catch (SQLException e) {
        	System.out.println(e.getMessage());
        }
        return instance;
    }
    
    public Connection getConnection() {
        return connection;
    }
	
	public boolean executePreparedRequest(String request, String value1, String value2) throws SQLException {
		try(PreparedStatement pstmt = connection.prepareStatement(request)) {
			pstmt.setString(1, value1);
			pstmt.setString(2, value2);
			return pstmt.executeUpdate() == 1;
		} 
	}
    
    public List<String> getSelectResult(String request, Object[] params) throws SQLException  {
    	List<String> res = new ArrayList<>();
    	if (!request.toLowerCase().startsWith("select")) {
    		throw new SQLException("SQL EXCEPTION RAISE: It's not a SELECT request");
    	}
    	try(PreparedStatement pstmt = connection.prepareStatement(request)) {
    		Utils.setUpPreparedStatment(pstmt, params);
    		ResultSet rs = pstmt.executeQuery();
    		while (rs.next()) {
    			int nColumns = rs.getMetaData().getColumnCount();
    			for (int i = 1; i <= nColumns; i++) {
    				res.add(rs.getMetaData().getColumnName(i) + " : " + rs.getString(i));
    			}
    		}
    		rs.close();
    	}
		return res;
    }
    
    
    /*
     * -------------------------
     * ----- REQUEST TABLE -----
     * -------------------------
     */
	
	public String getRequestTableUserCreation() {
		return "CREATE TABLE IF NOT EXISTS users ("
                + " username TEXT PRIMARY KEY NOT NULL, "
                + " password TEXT NOT NULL"
                + ");";
	}
	
	public String getRequestTableFTPCreation() {
		return "CREATE TABLE IF NOT EXISTS ftp ("
                + " ftp_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " host TEXT NOT NULL,"
                + " port INTEGER NOT NULL,"
                + "UNIQUE(host, port)"
                + ");";
	}
	
	public String getRequestTableUserFTPCreation() {
		return "CREATE TABLE IF NOT EXISTS user_ftp ("
				+ "username TEXT NOT NULL,"
				+ "ftp_id INT NOT NULL,"
				+ "alias TEXT NOT NULL,"
				+ "PRIMARY KEY(username, ftp_id),"
				+ "FOREIGN KEY (username) REFERENCES users(username) ON DELETE CASCADE,"
				+ "FOREIGN KEY (ftp_id) REFERENCES ftp(ftp_id) ON DELETE CASCADE,"
				+ "UNIQUE(username, alias)"
				+ ");";
	}
	
	public String getRequestTriggerCheckUsernameExisting() {
		return "CREATE TRIGGER IF NOT EXISTS check_username_exisiting " +
                "BEFORE INSERT ON user_ftp " +
                "FOR EACH ROW " +
                "BEGIN " +
                "   SELECT CASE " +
                "      WHEN NOT EXISTS (SELECT 1 FROM users WHERE username = NEW.username) THEN " +
                "       RAISE (ABORT, 'username doesn''t exist') " +
                "   END; " +
                "END;";
	}
	
	
	public void close() throws SQLException {
		connection.close();
	}

}
