package com.example.flopbox.resources;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

import com.example.flopbox.exceptionmapper.exception.AuthenticationException;
import com.example.flopbox.models.FTPModel;
import com.example.flopbox.models.FTPRequestModel;
import com.example.flopbox.models.FileMetadata;
import com.example.flopbox.service.FTPService;
import com.example.flopbox.utils.Utils;

import jakarta.annotation.Nonnull;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("{username}/ftp")
public class FTPResource {
	
	private FTPService ftpService;
	private static final String ENCODING = "UTF-8";
	
	@Inject
	public FTPResource(FTPService ftpService) {
		this.ftpService = ftpService;
	}
	
	
	@GET 
	@Produces(MediaType.APPLICATION_JSON)
	public Response getAllFTPServers(@PathParam("username") String username) throws SQLException {
		List<String> ftpservers = this.ftpService.getAllFTPServer(username);
		return Response.status(Response.Status.OK)
        .entity(ftpservers.stream().map(c -> c).collect(Collectors.joining("\n")))
        .build();
	}
	
	@POST
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	public Response addFTPServer(@Nonnull FTPModel ftp) throws SQLException, IllegalAccessException {
		List<String> fieldnames = Utils.getFieldsNull(ftp);
		if (!fieldnames.isEmpty()) {
			return Utils.getFieldError(fieldnames);
		}
		if (this.ftpService.addFTPServer(ftp)) {
			return Response.ok(ftp.getAlias() + " added with succes")
					.build();
		}
		else {
			return Response.serverError()
			.entity("Failed to add " + ftp.getAlias())
			.build();
		}
		
	}
	
	@DELETE
	@Path("/{alias}")
	@Produces(MediaType.APPLICATION_JSON)
	public Response deleteFTPServer(
			@PathParam("alias") String alias,
			@PathParam("username") String username,
			@HeaderParam("passwordFB") String passwordFB) throws SQLException, AuthenticationException {
		this.ftpService.checkAuthentication(username, passwordFB);
		if (this.ftpService.deleteFTPServer(alias, username)) {
			return Response.ok(alias + " deleted with succes")
					.build();
		}
		else {
			return Response.serverError()
					.entity("Failed to deleted " + alias)
					.build();
		}
		
	}
	
	@PATCH
	@Path("/{alias}/modify")
	@Produces(MediaType.APPLICATION_JSON)
	public Response modifyFTPServer(
			@PathParam("alias") String alias,
			@PathParam("username") String username,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("newAlias") String newAlias,
			@HeaderParam("newHost") String newHost,
			@HeaderParam("newPort") int newPort) throws SQLException, AuthenticationException {
		this.ftpService.checkAuthentication(username, passwordFB);
		FTPModel ftpModel = new FTPModel(username, newAlias, newHost, newPort);
		if (this.ftpService.modifyFTPServer(alias, ftpModel)) {
			return Response.ok(alias + " modified with succes")
					.build();
		}
		else {
			return Response.serverError()
					.entity("Failed to modified " + alias)
					.build();
		}
		
	}
	
	@GET
	@Path("/{alias}")
	@Produces(MediaType.APPLICATION_JSON)
	@Consumes(MediaType.APPLICATION_JSON)
	public Response getFTPTree(@PathParam("username") String username,
			@PathParam("alias") String alias,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP) throws SQLException, IOException, AuthenticationException {
		this.ftpService.checkAuthentication(username, passwordFB);
		StringBuilder treeStructure = this.ftpService.getFTPTree(alias, username, usernameFTP, passwordFTP,"/");
		return Response.ok(treeStructure.toString())
				.build();
		
	}
	
	@GET
	@Path("/{alias}/listing")
	@Produces(MediaType.APPLICATION_JSON)
	public Response getFTPMetaData(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP
			) throws SQLException, AuthenticationException, IOException {
		this.ftpService.checkAuthentication(username, passwordFB);
	    FTPRequestModel user = new FTPRequestModel(username, passwordFB, usernameFTP, passwordFTP);
	    List<FileMetadata> files = this.ftpService.getFilesWithMetadata(alias, user); 
	    return Response.ok(files).build();
	}
	
	@GET
	@Path("/{alias}/dl/{path: .+}")
	@Produces(MediaType.APPLICATION_OCTET_STREAM)
	public Response download(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP,
			@PathParam("path") String path) throws IOException, SQLException, AuthenticationException {
		this.ftpService.checkAuthentication(username, passwordFB);
		path = URLDecoder.decode(path, ENCODING);
		FTPRequestModel user = new FTPRequestModel(username, passwordFB, usernameFTP, passwordFTP);
		InputStream resourceStream = this.ftpService.downloadStream(alias, user, path);
		if (resourceStream != null) {
			return Response.ok(resourceStream, MediaType.APPLICATION_OCTET_STREAM)
                    .header("Content-Disposition", "attachment; filename=\"" + Paths.get(path).getFileName() + "\"")
                    .build();
		}
		else {
			return Response.serverError()
					.entity("Failed to download file or file inexisting")
					.build();
		}
	}
	
	@POST 
	@Path("/{alias}/upl")
	@Consumes(MediaType.MULTIPART_FORM_DATA)
	@Produces(MediaType.APPLICATION_JSON)
	public Response uploadFile(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP, 
			@HeaderParam("remoteFilePath") String remotePath,
			@FormParam("file") InputStream fileInputStream) throws IOException, SQLException, AuthenticationException {
		this.ftpService.checkAuthentication(username, passwordFB);
		remotePath = URLDecoder.decode(remotePath, ENCODING);
		FTPRequestModel user = new FTPRequestModel(username, passwordFB, usernameFTP, passwordFTP);
		if (this.ftpService.uploadFile(alias, user, fileInputStream, remotePath)) {
			return Response.ok("File upload with sucess.")
					.build();
		}
		else {
			return Response.serverError()
			.entity("Failed to upload file or file inexisting")
			.build();
		}
	}
	
	@POST 
	@Path("/{alias}/mkdir/{path: .+}")
	@Produces(MediaType.APPLICATION_JSON) 
	public Response mkdir(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@PathParam("path") String path,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP) throws IOException, SQLException, AuthenticationException {
		this.ftpService.checkAuthentication(username, passwordFB);
		path = URLDecoder.decode(path, ENCODING);
		FTPRequestModel user = new FTPRequestModel(username, passwordFB, usernameFTP, passwordFTP);
		if (this.ftpService.mkdir(alias, user, path)) {
			return Response.ok("directory : " + path + " created with sucess.")
					.build();
		}
		else {
			return Response.serverError()
					.entity("Failed to upload file")
					.build();
		}
	}
	
	@DELETE
	@Path("/{alias}/del/{path: .+}")
	@Produces(MediaType.APPLICATION_JSON) 
	public Response deleteResource(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@PathParam("path") String path,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP) throws SQLException, AuthenticationException, IOException {
		this.ftpService.checkAuthentication(username, passwordFB);
		path = URLDecoder.decode(path, ENCODING);
		FTPRequestModel user = new FTPRequestModel(username, passwordFB, usernameFTP, passwordFTP);
		if (this.ftpService.deleteResource(alias, user, path)) {
			return Response.ok("resource : " + path + " deleted with sucess.")
					.build();
		}
		else {
			return Response.serverError()
					.entity("Failed to deleted resource")
					.build();
		}
		
	}

	@PATCH
	@Path("/{alias}/rena/{path: .+}")
	@Produces(MediaType.APPLICATION_JSON)
	public Response renameResource(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@PathParam("path") String path,
			@HeaderParam("newPath") String newPath,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP) throws SQLException, AuthenticationException, IOException {
		this.ftpService.checkAuthentication(username, passwordFB);
		path = URLDecoder.decode(path, ENCODING);
		newPath = URLDecoder.decode(newPath, ENCODING);
		FTPRequestModel user = new FTPRequestModel(username,passwordFB, usernameFTP, passwordFTP);
		if (this.ftpService.rename(alias,user,path,newPath)){
			return Response.ok("resource : "+path+" renamed with sucess.")
					.build();
		}
		else {
			return Response.serverError()
					.entity("Failed to rename resource")
					.build();
		}
	}

	@DELETE
	@Path("/{alias}/deleted")
	@Produces(MediaType.APPLICATION_JSON)
	public Response emptyDeletedDirectory(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP) throws SQLException, AuthenticationException, IOException {
		this.ftpService.checkAuthentication(username, passwordFB);
		FTPRequestModel user = new FTPRequestModel(username,passwordFB, usernameFTP, passwordFTP);
		if (this.ftpService.deleteResource(alias,user,"deleted")){
			return Response.ok("deleted directory emptied successfully")
					.build();
		}else {
			return Response.serverError()
					.entity("Failed to empty deleted directory")
					.build();
		}
	}

	@PUT
	@Path("/{alias}/deleted/{path: .+}")
	@Produces(MediaType.APPLICATION_JSON)
	public Response retrieveResource(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@PathParam("path") String path,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP) throws SQLException, AuthenticationException, IOException {
		this.ftpService.checkAuthentication(username, passwordFB);
		path = URLDecoder.decode(path, ENCODING);
		FTPRequestModel user = new FTPRequestModel(username,passwordFB, usernameFTP, passwordFTP);
		String name = path.split("/")[path.split("/").length-1];
		if (this.ftpService.rename(alias,user,path,name)){
			return Response.ok("resource moved back to the root directory.")
					.build();
		}
		else {
			return Response.serverError()
					.entity("Failed to retrieve resource")
					.build();
		}
	}

	@GET
	@Path("/{alias}/deleted")
	@Produces(MediaType.APPLICATION_JSON)
	public Response getDeletedDirectoryTree(
			@PathParam("username") String username,
			@PathParam("alias") String alias,
			@HeaderParam("passwordFB") String passwordFB,
			@HeaderParam("usernameFTP") String usernameFTP,
			@HeaderParam("passwordFTP") String passwordFTP) throws SQLException, AuthenticationException, IOException {
		this.ftpService.checkAuthentication(username, passwordFB);
		StringBuilder treeStructure = this.ftpService.getFTPTree(alias, username, usernameFTP, passwordFTP,"/deleted");
		return Response.ok(treeStructure.toString())
				.build();

	}
}
