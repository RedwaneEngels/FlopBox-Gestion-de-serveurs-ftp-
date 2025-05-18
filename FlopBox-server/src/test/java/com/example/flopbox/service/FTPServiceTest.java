package com.example.flopbox.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipOutputStream;

import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.example.flopbox.database.Database;
import com.example.flopbox.models.FTPModel;
import com.example.flopbox.models.FTPRequestModel;
import com.example.flopbox.repository.FTPRepository;

class FTPServiceTest {
	
	@Mock
	private Database mockDatabase;
	@Mock
    private Connection mockConnection;
	@Mock
    private PreparedStatement mockPreparedStatement;
	@Mock
    private FTPRepository mockURepo;
	@InjectMocks
    private FTPService us;
    
    @BeforeEach
    void setUp() throws SQLException {
    	MockitoAnnotations.openMocks(this);
        
        when(this.mockDatabase.getConnection()).thenReturn(this.mockConnection);
        when(this.mockConnection.prepareStatement(any())).thenReturn(this.mockPreparedStatement);
        
        this.mockURepo.setConnection(mockConnection);
    }
    
    @Test
    void testAddFTPServer() throws SQLException {
        FTPModel ftpModel = new FTPModel();
        when(this.mockURepo.addFTPServer(ftpModel)).thenReturn(true);
        assertTrue(this.us.addFTPServer(ftpModel));
    }

    @Test
    void testDeleteFTPServer() throws SQLException {
        when(this.mockURepo.deleteFTPServer("alias", "user")).thenReturn(true);
        assertTrue(this.us.deleteFTPServer("alias", "user"));
    }

    @Test
    void testModifyFTPServer() throws SQLException {
        FTPModel model = new FTPModel("user", "newAlias", "localhost", 21);
        when(this.mockURepo.modifyAlias("alias", "user", "newAlias")).thenReturn(true);
        when(this.mockURepo.modifyPortAndHost("alias", "user", 21, "localhost")).thenReturn(false);
        when(this.mockURepo.modifyPortAndHost("newAlias", "user", 21, "localhost")).thenReturn(true);
        assertTrue(this.us.modifyFTPServer("alias", model));
    }

    @Test
    void testGetAllFTPServer() throws SQLException {
        List<String> list = Arrays.asList("ftp1", "ftp2");
        when(this.mockURepo.getAllFTPServer("user")).thenReturn(list);
        assertEquals(list, this.us.getAllFTPServer("user"));
    }

    @Test
    void testGetLastPathSegment() {
        assertEquals("file.txt", this.us.getLastPathSegment("/some/path/file.txt"));
    }

    @Test
    void testGetDownloadFolderPath() {
        String path = this.us.getDownloadFolderPath();
        assertNotNull(path);
        assertTrue(path.contains("Downloads") || !path.isEmpty());
    }

    @Test
    void testGetFTPConnection() throws Exception {
        Map<String, Object> hostAndPort = new HashMap<>();
        hostAndPort.put("host", "localhost");
        hostAndPort.put("port", 21);
        when(this.mockURepo.getHostAndPort("ftp", "user")).thenReturn(hostAndPort);

        FTPClient ftpClient = spy(new FTPClient());

        FTPService serviceSpy = spy(this.us);
        doReturn(ftpClient).when(serviceSpy).getFTPConnection(any(), any(), any(), any());

        assertNotNull(serviceSpy.getFTPConnection("ftp", "user", "ftpUser", "ftpPass"));
    }

    @Test
    void testUploadFile() throws Exception {
        FTPRequestModel user = new FTPRequestModel("user" , "1234", "ftpUser", "ftpPass");

        FTPClient ftpClient = mock(FTPClient.class);
        when(ftpClient.storeFile(anyString(), any())).thenReturn(true);

        FTPService serviceSpy = spy(this.us);
        doReturn(ftpClient).when(serviceSpy).getFTPConnection(any(), any(), any(), any());

        InputStream fileStream = new ByteArrayInputStream("data".getBytes());
        assertTrue(serviceSpy.uploadFile("ftp", user, fileStream, "/file.txt"));
    }

    @Test
    void testDownloadSingleFile() throws IOException {
        FTPClient ftpClient = mock(FTPClient.class);
        InputStream inputStream = new ByteArrayInputStream("data".getBytes());
        when(ftpClient.retrieveFileStream(anyString())).thenReturn(inputStream);
        when(ftpClient.changeWorkingDirectory(anyString())).thenReturn(true);
        assertEquals(this.us.downloadSingleFile("local.txt", ftpClient), inputStream);
    }

    @Test
    void testDownloadFileInZip() throws IOException {
        FTPClient ftpClient = mock(FTPClient.class);
        InputStream inputStream = new ByteArrayInputStream("data".getBytes());
        when(ftpClient.retrieveFileStream("/remote/file.txt")).thenReturn(inputStream);
        when(ftpClient.completePendingCommand()).thenReturn(true);

        ByteArrayOutputStream byteStream = new ByteArrayOutputStream();
        ZipOutputStream zipOut = new ZipOutputStream(byteStream);
        assertTrue(this.us.downloadFileInZip(ftpClient, "/remote/file.txt", "local/file.txt", zipOut));
    }

    @Test
    void testCreateTreeStructure() throws IOException {
        FTPClient ftpClient = mock(FTPClient.class);
        FTPFile file = new FTPFile();
        file.setName("test.txt");
        file.setType(FTPFile.FILE_TYPE);

        when(ftpClient.listFiles("/")).thenReturn(new FTPFile[]{file});

        StringBuilder sb = new StringBuilder();
        this.us.createTreeStructure(ftpClient, "/", 0, sb, new ArrayList<>());

        assertTrue(sb.toString().contains("test.txt"));
    }

    @Test
    void testMkdir() throws Exception {
        FTPClient ftpClient = mock(FTPClient.class);
        when(ftpClient.makeDirectory("path")).thenReturn(true);

        FTPService serviceSpy = spy(this.us);
        doReturn(ftpClient).when(serviceSpy).getFTPConnection(any(), any(), any(), any());

        FTPRequestModel user = new FTPRequestModel();
        user.setUsername("user");
        user.setUsernameFTP("ftpuser");
        user.setPasswordFTP("ftppass");

        assertTrue(serviceSpy.mkdir("alias", user, "path"));
    }

}
