package com.example.flopbox.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.flopbox.database.Database;
import com.example.flopbox.models.FTPModel;
import com.example.flopbox.utils.Utils;

import jakarta.inject.Singleton;

@Singleton
public class FTPRepository {
	
	private Connection conn;
	private static Database db = Database.getInstance();
	
	public FTPRepository() {
		this.conn = db.getConnection();
	}
	
	public void setConnection(Connection conn) {
		this.conn = conn;
	}

	
	/**
	 * get ftp id thank to param and a query corresponding to a correct sql request
	 * @param sql
	 * @param params
	 * @return
	 * @throws SQLException
	 */
	public int getFTPIdFromQuery(String request, Object[] params) throws SQLException {
	    int id = -1;
	    try (PreparedStatement pstmt = conn.prepareStatement(request)) {
	        Utils.setUpPreparedStatment(pstmt, params);
	        ResultSet rs = pstmt.executeQuery();
    		if (rs.next()) {
                id = rs.getInt("ftp_id");
            }
    		rs.close();
	    }
	    return id;
	}
	
	/**
	 * get an element from a table and thank to the id. the table must be write in the request and the request must be
	 * a correct request.
	 * @param request
	 * @param id
	 * @return
	 * @throws SQLException
	 */
	public Object getElementInTableWithId(String request, int id) throws SQLException {
		Object element = null;
		try (PreparedStatement pstmt = conn.prepareStatement(request)) {
			pstmt.setInt(1, id);
			ResultSet rs = pstmt.executeQuery();
    		if (rs.next()) {
                element = rs.getObject(1);
            }
		}
		return element;
		
	}
	
	/**
	 * Get the hostname and the port from a ftp server thank to an alias and an username
	 * @param alias - the alias given to ftp server
	 * @param username - the user who want the ftp servers
	 * @return a map that contains the port and host as keys and their respective values ​​as values
	 * @throws SQLException
	 */
	public Map<String, Object> getHostAndPort(String alias, String username) throws SQLException {
		Map<String, Object> res = new HashMap<>();
		
		try(PreparedStatement pstmt = conn.prepareStatement("select host, port from ftp "
				+ "join user_ftp uf using(ftp_id) "
				+ "where username=? and alias=?;")) {
			pstmt.setString(1, username);
			pstmt.setString(2, alias);
			ResultSet rs = pstmt.executeQuery();
			while (rs.next()) {
				res.put("host", rs.getString("host"));
				res.put("port", rs.getInt("port"));
			}
			rs.close();
		}
		return res;
	}
	
	
	/**
	 * Get a params array of size 2 with in value 1 a host and value 2 a port depending on the values of newHost and 
	 * newPort.
	 * @param oldPort
	 * @param newPort
	 * @param oldHost
	 * @param newHost
	 * @return
	 * @throws SQLException
	 */
	public Object[] getParamsDependingOnHostAndPort(int oldPort, int newPort, String oldHost, String newHost)  {
		Object[] params = new Object[2];
		if (newPort <= 0 && newHost != null) {
			params[1] = newHost; params[0] = oldPort; 
		}
		else if (newPort > 0 && newHost == null) {
			params[1] = oldHost; params[0] = newPort; 
		}
		else {
			params[1] = newHost; params[0] = newPort; 
		}
		return params;
		
	}
	
	/**
	 * add a ftp server for a users. if the ftp server already exists, insert only the user and his alias with the 
	 * ftp server id into the ftp_server table or insert the ftp server into the ftp table before.
	 * @param ftp
	 * @return
	 * @throws SQLException
	 */
	public boolean addFTPServer(FTPModel ftp) throws SQLException {
		Object[] params = {ftp.getHost(), ftp.getPort()};
		int ftpId = this.getFTPIdFromQuery("select ftp_id from ftp where host=? and port=?;", params);
		if (ftpId == -1) {
			return this.insertIntoFtpTbl(ftp.getHost(), ftp.getPort()) && this.addFTPServer(ftp);
		}
		return this.insertIntoUserFtpTbl(ftp.getUsername(), ftpId, ftp.getAlias());
	}
	
	public List<String> getAllFTPServer(String username) throws SQLException {
		Object[] params = {username};
		return db.getSelectResult("select ftp_id, host, port, alias from ftp  "
				+ "join user_ftp using(ftp_id) where username=?;", params);
	}
	
	/**
	 * Delete a ftp server depending on the alias and the username 
	 * @param alias
	 * @param username
	 * @return
	 * @throws SQLException
	 */
	public boolean deleteFTPServer(String alias, String username) throws SQLException {
		try (PreparedStatement pstmt = conn.prepareStatement("delete from user_ftp "
				+ "where alias=? and username=?;") ) {
			pstmt.setString(1, alias);
			pstmt.setString(2, username);
			return pstmt.executeUpdate() == 1;
		}
	}
	
	/**
	 * Modify the alias in the database.
	 * @param alias
	 * @param username
	 * @param newAlias
	 * @return
	 * @throws SQLException
	 */
	public boolean modifyAlias(String alias, String username, String newAlias) throws SQLException {
		if (newAlias != null) {
			try(PreparedStatement pstmt = conn.prepareStatement("update user_ftp set alias=? where username=? and alias=?;")){
					pstmt.setString(1,newAlias);
					pstmt.setString(2,username);
					pstmt.setString(3,alias);
					return pstmt.executeUpdate() == 1;
			}
		}
		return true;
	}
	
	/**
	 * Modify the host and/or the port by creating a new ftp server in the ftp table depending on the values of newPort
	 * and newHost. If one of the two values ​​is null so the method claim an old value corresponding with the id get 
	 * thank to the alias and the username.
	 * @param alias
	 * @param username
	 * @param newPort
	 * @param newHost
	 * @return
	 * @throws SQLException
	 */
	public boolean modifyPortAndHost(String alias, String username, int newPort, String newHost) throws SQLException {
		if (newPort > 0 || newHost != null) {
			Object[] params = {alias, username};
			int id;
			if ((id = this.getFTPIdFromQuery("select ftp_id from user_ftp where alias=? and username=?",params)) == -1) return false;
			String oldHost;
			int oldPort;
			if ((oldHost = (String) this.getElementInTableWithId("select host from ftp where ftp_id=? ", id)) == null) return false;
			if ((oldPort = (int) this.getElementInTableWithId("select port from ftp where ftp_id=? ", id)) == 0) return false;
			if (!this.verifyPortsAndHostsAndInsertIntoFtpTbl(oldPort, newPort, oldHost, newHost)) return false;
			if ((id = this.getFTPIdFromQuery("select ftp_id from ftp where port=? and host=?",this.getParamsDependingOnHostAndPort(oldPort, newPort, oldHost, newHost))) == -1) return false;
			return this.changeIdInUserFTPTable(id, alias, username);
		}
		return true;
	}
	
	/**
	 * change the id in the user_ftp table 
	 * @param id
	 * @param alias
	 * @param username
	 * @return
	 * @throws SQLException
	 */
	public boolean changeIdInUserFTPTable(int id, String alias, String username) throws SQLException {
		try(PreparedStatement pstmt = conn.prepareStatement("update user_ftp set ftp_id=? where alias=? and username=?;")){
			pstmt.setInt(1, id);
			pstmt.setString(2,alias);
			pstmt.setString(3,username);
			return pstmt.executeUpdate() == 1;
	}
	}
	
	/**
	 * Insert a new line in the ftp table depending on the existing of the new port and the nes host
	 * @param oldPort
	 * @param newPort
	 * @param oldHost
	 * @param newHost
	 * @return
	 * @throws SQLException
	 */
	public boolean verifyPortsAndHostsAndInsertIntoFtpTbl(int oldPort, int newPort, String oldHost, String newHost) throws SQLException {
		if (newPort <= 0 && newHost != null) {
			return this.isInFtptable(newHost, oldPort) || this.insertIntoFtpTbl(newHost, oldPort);
		}
		else if (newPort > 0 && newHost == null) {
			return  this.isInFtptable(oldHost, newPort) || this.insertIntoFtpTbl(oldHost, newPort);
		}
		else {
			return this.isInFtptable(newHost, newPort) || this.insertIntoFtpTbl(newHost, newPort);
		}
		
	}
	
	/**
	 * Insert a host and a port into the ftp table. if the couple host and port already exists we ignore the error 
	 * to return false 
	 * @param host
	 * @param port
	 * @return
	 * @throws SQLException
	 */
	public boolean insertIntoFtpTbl(String host, int port) throws SQLException {
		try(PreparedStatement pstmt = conn.prepareStatement("insert into ftp(host,port) values(?,?) "
				+ "on conflict (host, port) do nothing;")) {
			pstmt.setString(1, host);
			pstmt.setInt(2, port);
			return pstmt.executeUpdate() == 1;
		}
	}
	
	/**
	 * Insert a username, a ftp id and an alias into the user_ftp table. return true if the insert is correct. 
	 * @param username
	 * @param ftpId
	 * @param alias
	 * @return
	 * @throws SQLException -  if a database access error occurs 
	 */
	public boolean insertIntoUserFtpTbl(String username, int ftpId, String alias) throws SQLException {
		try(PreparedStatement pstmt = conn.prepareStatement("insert into user_ftp(username, ftp_id, alias) values(?,?,?);")) {
			pstmt.setString(1, username);
			pstmt.setInt(2, ftpId);
			pstmt.setString(3, alias);
			return pstmt.executeUpdate() == 1;
		}
	}
	
	/**
	 * Verify if the host and the port are in the ftp table.
	 * @param host
	 * @param port
	 * @return
	 * @throws SQLException
	 */
	public boolean isInFtptable(String host, int port) throws SQLException {
		try(PreparedStatement pstmt = conn.prepareStatement("select host, port from ftp where host=? and port=?")) {
			pstmt.setString(1, host);
			pstmt.setInt(2, port);
			return pstmt.executeQuery().next();
		}
	}
	
	public boolean checkAuthentication(String username, String password) throws SQLException {
		try(PreparedStatement pstmt = conn.prepareStatement("select username from users where username=? and password=?")){
			pstmt.setString(1, username);
			pstmt.setString(2, password);
			return pstmt.executeQuery().next();
		}
	}
}
