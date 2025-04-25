package com.example.flopbox.exceptionmapper;

import com.example.flopbox.exceptionmapper.exception.AuthenticationException;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;

public class AuthenticationExceptionMapper implements ExceptionMapper<AuthenticationException> {

	@Override
	public Response toResponse(AuthenticationException exception) {
		return Response.status(Response.Status.UNAUTHORIZED)
				.entity(exception)
				.build();
	}
	
	

}
