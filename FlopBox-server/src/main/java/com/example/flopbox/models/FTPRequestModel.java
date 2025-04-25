package com.example.flopbox.models;

import com.fasterxml.jackson.annotation.*;

public class FTPRequestModel extends UserModel {
	
	@JsonProperty("usernameFTP")
    private String usernameFTP;
    
	@JsonProperty("passwordFTP")
    private String passwordFTP;
	
    public FTPRequestModel() {}  

    public FTPRequestModel(String usernameFB, String passwordFB, String usernameFTP, String passwordFTP) {
    	super(usernameFB, passwordFB);
        this.usernameFTP = usernameFTP;
        this.passwordFTP = passwordFTP;
    }

	/**
	 * @return the usernameFTP
	 */
	public String getUsernameFTP() {
		return usernameFTP;
	}

	/**
	 * @param usernameFTP the usernameFTP to set
	 */
	public void setUsernameFTP(String usernameFTP) {
		this.usernameFTP = usernameFTP;
	}

	/**
	 * @return the passwordFTP
	 */
	public String getPasswordFTP() {
		return passwordFTP;
	}

	/**
	 * @param passwordFTP the passwordFTP to set
	 */
	public void setPasswordFTP(String passwordFTP) {
		this.passwordFTP = passwordFTP;
	}

}
