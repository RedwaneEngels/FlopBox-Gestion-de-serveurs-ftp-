package com.example.flopbox.exceptionmapper;

import java.sql.SQLException;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class SQLExceptionMapper implements ExceptionMapper<SQLException> {

	@Override
	public Response toResponse(SQLException exception) {
		return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity("INTERNAL SERVER ERROR: " + exception.getMessage())
                .build();
	}

}
