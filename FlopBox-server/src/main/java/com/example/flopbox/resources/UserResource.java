package com.example.flopbox.resources;

import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

import com.example.flopbox.models.UserModel;
import com.example.flopbox.service.UserService;
import com.example.flopbox.utils.Utils;

import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/users")
public class UserResource {
	
	private UserService userService;

	
	@Inject
	public UserResource(UserService us) {
		this.userService = us;
	}
	
	@POST 
	@Consumes(MediaType.APPLICATION_JSON)
	@Produces(MediaType.APPLICATION_JSON)
	public Response addUser(@Nonnull UserModel user) throws SQLException, IllegalAccessException {
		List<String> fieldnames = Utils.getFieldsNull(user);
		if (!fieldnames.isEmpty()) {
			return Utils.getFieldError(fieldnames);
		}
		if (this.userService.addUser(user)) {
			return Response.ok(user.getUsername() + " add with succes")
					.build();
		}
		else {
			return Response.serverError()
			.entity("Failed to add " + user.getUsername())
			.build();
		}
	}
	
	@POST
	@Path("/delete")
	@Consumes(MediaType.APPLICATION_JSON)
	@Produces(MediaType.APPLICATION_JSON)
	public Response deleteUser(@Nonnull UserModel user) throws SQLException, IllegalAccessException {
		List<String> fieldnames = Utils.getFieldsNull(user);
		if (!fieldnames.isEmpty()) {
			return Utils.getFieldError(fieldnames);
		}
		if (this.userService.deleteUser(user)) {
			return Response.ok( user.getUsername() + " delete with succes")
					.build();
		}
		else {
			return Response.serverError()
			.entity("Failed to deleted " + user.getUsername() + " user not existing or incorrect password")
			.build();
		}
		
	}
	
	
	@GET
	@Produces(MediaType.APPLICATION_JSON)
	public Response getUsernames() throws SQLException {
		List<String> usernames = this.userService.getUsernames();
		return Response.status(Response.Status.OK)
        .entity(usernames.stream().map(c -> c).collect(Collectors.joining("\n")))
        .build();
	}

}
