package com.example.flopbox.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;

import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import com.example.flopbox.database.Database;
import com.example.flopbox.exceptionmapper.exception.AuthenticationException;
import com.example.flopbox.models.FTPModel;
import com.example.flopbox.models.FTPRequestModel;
import com.example.flopbox.repository.FTPRepository;
import com.example.flopbox.resources.FTPResource;
import com.example.flopbox.service.FTPService;
import com.example.flopbox.utils.Utils;

import jakarta.ws.rs.core.Response;

class FTPResourceTest {

	@Mock
	private FTPClient mockFTPClient;
	@Mock
	private Database mockDatabase;
	@Mock
    private Connection mockConnection;
	@Mock
    private PreparedStatement mockPreparedStatement;
	@Mock
    private FTPRepository mockFTPRepo;
    private FTPService ftpS;
    private FTPResource ftpR;
    
    @BeforeEach
    void setUp() throws SQLException {
    	MockitoAnnotations.openMocks(this);
        
    	this.ftpS = Mockito.spy(new FTPService(this.mockFTPRepo));
        this.ftpR = new FTPResource(this.ftpS);
        
        when(this.mockDatabase.getConnection()).thenReturn(this.mockConnection);
        when(this.mockConnection.prepareStatement(any())).thenReturn(this.mockPreparedStatement);
        when(this.mockFTPRepo.checkAuthentication("user", "1234")).thenReturn(true);
        
        this.mockFTPRepo.setConnection(mockConnection);
    }
    
    @Test
    void testAddFTPServerSuccess() throws Exception {
        FTPModel ftp = new FTPModel("user", "local", "localhost", 21);

        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(ftp)).thenReturn(Collections.emptyList());

        when(this.mockFTPRepo.addFTPServer(ftp)).thenReturn(true); 
        Response response = this.ftpR.addFTPServer(ftp);

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("succes"));
        }
    }
    
    @Test
    void testAddFTPServerMissingFields() throws Exception {
        FTPModel ftp = new FTPModel();
        ftp.setUsername("user");

        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(ftp)).thenReturn(Arrays.asList("alias", "host", "port"));
            
        when(Utils.getFieldError(any())).thenReturn(Response.status(Response.Status.BAD_REQUEST).entity("Failed to add ").build());
        when(this.mockFTPRepo.addFTPServer(ftp)).thenReturn(false); 
        Response response = this.ftpR.addFTPServer(ftp);

        assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("Failed"));
        }
    }
    
    @Test
    void testAddFTPServerError() throws Exception {
        FTPModel ftp = new FTPModel();

        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(ftp)).thenReturn(Collections.emptyList());
        when(this.mockFTPRepo.addFTPServer(ftp)).thenReturn(false);

        Response response = this.ftpR.addFTPServer(ftp);

        assertEquals(500, response.getStatus());
        }
    }
    
    @Test
    void testDeleteFTPServerSuccess() throws Exception {
        when(this.mockFTPRepo.deleteFTPServer("local", "user")).thenReturn(true);
        Response response = this.ftpR.deleteFTPServer("local", "user", "1234");
        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("succes"));
    }

    @Test
    void testDeleteFTPServerError() throws Exception {
        when(this.mockFTPRepo.deleteFTPServer("local", "user")).thenReturn(false);
        Response response = this.ftpR.deleteFTPServer("local", "user", "1234");
        assertEquals(500, response.getStatus());
    }
    
    @Test
    void testModifyFTPServerSuccess() throws Exception {
        when(this.mockFTPRepo.modifyAlias("local", "user", "newLocal")).thenReturn(true);
        when(this.mockFTPRepo.modifyPortAndHost("local", "user", 22, "newHost")).thenReturn(true);
        Response response = this.ftpR.modifyFTPServer("local", "user", "1234", "newLocal", "newHost", 22);
        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("succes"));
    }
    
    @Test
    void testModifyFTPServerFailure() throws Exception {
        when(this.mockFTPRepo.modifyAlias("local", "user", "newLocal")).thenReturn(false);
        Response response = this.ftpR.modifyFTPServer("local", "user", "1234", "newLocal", "newHost", 22);
        assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("Failed to modified"));
    }
    
    @Test
    void testGetFTPTreeSuccess() throws Exception {
        doReturn(this.mockFTPClient).when(this.ftpS).getFTPConnection("local", "user", "bob", "sesame");
        when(this.mockFTPClient.logout()).thenReturn(true);
        doNothing().when(this.mockFTPClient).disconnect();
        doAnswer(invocation -> {
            StringBuilder tree = invocation.getArgument(3); 
            tree.append("mockedTree"); 
            return null;
        }).when(this.ftpS).createTreeStructure(eq(this.mockFTPClient), eq("/"), eq(0), any(StringBuilder.class), anyList());

        Response response = this.ftpR.getFTPTree("user", "local", "1234", "bob", "sesame");
        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertEquals("mockedTree", response.getEntity());
    }
    
    @Test
    void testDownloadSuccess() throws Exception {
        FTPFile mockFile = mock(FTPFile.class);
        InputStream inputStream = new ByteArrayInputStream("data".getBytes());
        when(mockFile.isFile()).thenReturn(true);
        when(mockFile.getName()).thenReturn("file.txt");

        when(this.mockFTPClient.listFiles("folder/file.txt")).thenReturn(new FTPFile[]{mockFile});
        when(this.mockFTPClient.changeWorkingDirectory("folder/file.txt")).thenReturn(false);

        doReturn(this.mockFTPClient).when(this.ftpS).getFTPConnection("local", "user", "bob", "sesame");
        doReturn(inputStream).when(this.mockFTPClient).retrieveFileStream(anyString());
        doReturn(inputStream).when(this.ftpS).downloadSingleFile(anyString(), eq(this.mockFTPClient));
        Response response = this.ftpR.download("user", "local", "1234", "bob", "sesame", "folder/file.txt");
        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertEquals(response.getEntity(), inputStream);
    }

    @Test
    void testDownloadFailure() throws Exception {
    	InputStream inputStream = new ByteArrayInputStream("data".getBytes());
    	FTPRequestModel request = new FTPRequestModel("user" , "1234", "ftpUser", "ftpPass");
    	
        when(this.mockFTPClient.listFiles("folder/file.txt")).thenReturn(new FTPFile[0]);
        when(this.mockFTPClient.changeWorkingDirectory("folder/file.txt")).thenReturn(false);
        
        doReturn(this.mockFTPClient).when(this.ftpS).getFTPConnection("local", "user", "bob", "sesame");
        doReturn(inputStream).when(this.mockFTPClient).retrieveFileStream(anyString());
        doReturn(null).when(this.ftpS).downloadStream("local", request, "folder/file.txt");
        
        IOException exception = assertThrows(IOException.class, () -> {
        	this.ftpR.download("user", "local", "1234", "bob", "sesame", "folder/file.txt");
        });
        assertTrue(exception.getMessage().contains("Failed"));
    }
    
    @Test
    void testUploadFileSuccess() throws Exception {
    	InputStream fileStream = new ByteArrayInputStream("fakeContent".getBytes());
        doReturn(this.mockFTPClient).when(this.ftpS).getFTPConnection("local", "user", "bob", "sesame");
        when(this.mockFTPClient.storeFile("remotePath/file.txt", fileStream)).thenReturn(true);

        Response response = this.ftpR.uploadFile("user", "local", "1234", "bob", "sesame", "remotePath/file.txt", fileStream);

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("sucess"));
    }

    @Test
    void testUploadFileFailure() throws Exception {
        InputStream fileStream = new ByteArrayInputStream("fakeContent".getBytes());
        doReturn(this.mockFTPClient).when(this.ftpS).getFTPConnection("local", "user", "bob", "sesame");
        when(this.mockFTPClient.storeFile("remotePath/file.txt", fileStream)).thenReturn(false);

        Response response = this.ftpR.uploadFile("user", "local", "1234", "bob", "sesame", "remotePath/file.txt", fileStream);

        assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("Failed to upload"));
    }
    
    @Test
    void testMkdirSuccess() throws Exception {
        doReturn(this.mockFTPClient).when(this.ftpS).getFTPConnection("local", "user", "bob", "sesame");
        when(this.mockFTPClient.makeDirectory("new/folder")).thenReturn(true);

        Response response = this.ftpR.mkdir("user", "local", "new/folder", "1234", "bob", "sesame");

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("sucess"));
    }

    @Test
    void testMkdirFailure() throws Exception {
        doReturn(this.mockFTPClient).when(this.ftpS).getFTPConnection("local", "user", "bob", "sesame");
        when(this.mockFTPClient.makeDirectory("new/folder")).thenReturn(false);

        Response response = this.ftpR.mkdir("user", "local", "new/folder", "1234", "bob", "sesame");

        assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("Failed"));
    }
    
    @Test
    void testChekAuthenticationFailed() throws Exception {
    	when(this.mockFTPRepo.checkAuthentication("user", "1234")).thenReturn(false);
    	AuthenticationException exception = assertThrows(AuthenticationException.class, () -> {
    		this.ftpR.getFTPTree("user", "local", "1234", "bob", "sesame");
        });
        assertTrue(exception.getMessage().contains("Failed"));
    }



	
}
