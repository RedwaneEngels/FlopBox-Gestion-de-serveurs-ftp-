package com.example.flopbox.exceptionmapper;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class IllegalAccessExceptionMapper implements ExceptionMapper<IllegalAccessException> {

	@Override
	public Response toResponse(IllegalAccessException exception) {
		return Response.status(Response.Status.FORBIDDEN)
                .entity("Access to this resource is forbidden: " + exception.getMessage())
                .build();
	}

}
