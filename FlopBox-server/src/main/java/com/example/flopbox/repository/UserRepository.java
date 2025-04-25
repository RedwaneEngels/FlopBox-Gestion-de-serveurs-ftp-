package com.example.flopbox.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import com.example.flopbox.database.Database;
import com.example.flopbox.models.UserModel;

import jakarta.inject.Singleton;

@Singleton
public class UserRepository {
	
	private static Database db = Database.getInstance();
	
	private Connection conn;
	
	public UserRepository(){
		this.conn = db.getConnection();
	}
	
	public void setConnection(Connection conn) {
		this.conn = conn;
	}
	
	/**
	 * Delete a user from th database.
	 * @param user
	 * @return
	 * @throws SQLException
	 */
	public boolean deleteUser(UserModel user) throws SQLException {
		return executePreparedRequestAndGetResponse("DELETE from users where username=? and password=?", user);
	}
	
	/**
	 * Add a user in the database.
	 * @param user
	 * @return
	 * @throws SQLException
	 */
	public boolean addUser(UserModel user) throws SQLException {
		return executePreparedRequestAndGetResponse("INSERT into users(username, password) VALUES(?,?)", user);
	}
	
	/**
	 * Execute a prepared sql request with @UserModel 
	 * @param request
	 * @param user
	 * @return
	 * @throws SQLException
	 */
	public boolean executePreparedRequestAndGetResponse(String request, UserModel user) throws SQLException {
		try(PreparedStatement pstmt = conn.prepareStatement(request)) {
			pstmt.setString(1, user.getUsername());
			pstmt.setString(2, user.getPassword());
			return	pstmt.executeUpdate() == 1;
		} 
	}
	
	/**
	 * Get all usernames in the database
	 * @return
	 * @throws SQLException
	 */
	public List<String> getUsernames() throws SQLException {
		Object[] params = {};
		return db.getSelectResult("SELECT username FROM users", params);
	}
}

