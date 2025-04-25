package com.example.flopbox.exceptionmapper.exception;

@SuppressWarnings("serial")
public class AuthenticationException extends Exception {

	public AuthenticationException(String message) {
		super(message);
	}
}
