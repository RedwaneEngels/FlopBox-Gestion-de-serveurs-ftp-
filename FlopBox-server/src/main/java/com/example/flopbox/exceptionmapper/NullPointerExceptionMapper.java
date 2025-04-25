package com.example.flopbox.exceptionmapper;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class NullPointerExceptionMapper implements ExceptionMapper<NullPointerException> {

	@Override
	public Response toResponse(NullPointerException exception) {
		return Response.status(Response.Status.BAD_REQUEST)
		        .entity("Missing or empty parameter.")
		        .build();
	}
	
	

}
