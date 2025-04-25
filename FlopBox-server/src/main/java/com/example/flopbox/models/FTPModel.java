package com.example.flopbox.models;

import com.fasterxml.jackson.annotation.*;

public class FTPModel {
	
	@JsonProperty("username")
	private String username;
	
	@JsonProperty("alias")
	private String alias;
	
	@JsonProperty("host")
	private String host;
	
	@JsonProperty("port")
	private int port;
	
	public FTPModel() {}
	
	public FTPModel(String username, String alias, String host, int port) {
		this.username = username;
		this.alias = alias;
		this.host = host;
		this.port = port;
	}

	/**
	 * @return the username
	 */
	public String getUsername() {
		return username;
	}

	/**
	 * @param username the username to set
	 */
	public void setUsername(String username) {
		this.username = username;
	}

	/**
	 * @return the alias
	 */
	public String getAlias() {
		return alias;
	}

	/**
	 * @param alias the alias to set
	 */
	public void setAlias(String alias) {
		this.alias = alias;
	}

	/**
	 * @return the host
	 */
	public String getHost() {
		return host;
	}

	/**
	 * @param host the host to set
	 */
	public void setHost(String host) {
		this.host = host;
	}

	/**
	 * @return the port
	 */
	public int getPort() {
		return port;
	}

	/**
	 * @param port the port to set
	 */
	public void setPort(int port) {
		this.port = port;
	}

}
