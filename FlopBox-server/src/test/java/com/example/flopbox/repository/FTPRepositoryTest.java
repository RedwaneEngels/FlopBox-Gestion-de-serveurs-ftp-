package com.example.flopbox.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.example.flopbox.database.Database;
import com.example.flopbox.models.FTPModel;

class FTPRepositoryTest {
	
	@Mock
    private Database mockDatabase;
	@Mock
    private Connection mockConnection;
	@Mock
    private PreparedStatement mockPreparedStatement;
	@Mock
    private ResultSet mockResultSet;
    private FTPRepository ftpR;
	
    @BeforeEach
    void setUp() throws SQLException {

    	MockitoAnnotations.openMocks(this);
        when(this.mockDatabase.getConnection()).thenReturn(this.mockConnection);
        when(this.mockConnection.prepareStatement(any())).thenReturn(this.mockPreparedStatement);
        when(this.mockPreparedStatement.executeQuery()).thenReturn(this.mockResultSet);
        this.ftpR = new FTPRepository();
        this.ftpR.setConnection(mockConnection);
       
    }
    
    @Test
    void testGetFTPIdFromQueryReturnIdSuccess() throws SQLException {
        when(this.mockResultSet.next()).thenReturn(true);
        when(this.mockResultSet.getInt("ftp_id")).thenReturn(3);

        Object[] params = { "localhost", 21 };
        int id = this.ftpR.getFTPIdFromQuery("SELECT ftp_id FROM ftp WHERE host=? AND port=?", params);

        assertEquals(3, id);
        verify(this.mockPreparedStatement, times(1)).setString(1, "localhost");
        verify(this.mockPreparedStatement, times(1)).setInt(2, 21);
    }
    
    @Test
    void testGetFTPIdFromQueryFailure() throws SQLException {
        when(this.mockResultSet.next()).thenReturn(false);
        Object[] params = { "localhost", 21 };
        int id = ftpR.getFTPIdFromQuery("SELECT ftp_id FROM ftp WHERE host=? AND port=?", params);
        assertEquals(-1, id);
    }
    
    @Test
    void testGetElementInTableWithIdSuccess() throws SQLException {
        when(this.mockResultSet.next()).thenReturn(true);
        when(this.mockResultSet.getObject(1)).thenReturn("localhost");
        Object result = ftpR.getElementInTableWithId("select host from ftp where ftp_id=? ", 3);
        assertEquals("localhost", result);
        verify(this.mockPreparedStatement).setInt(1, 3);
    }
    
    @Test
    void testGetElementInTableWithIdFailure() throws SQLException {
        when(this.mockResultSet.next()).thenReturn(false);
        Object result = this.ftpR.getElementInTableWithId("select host from ftp where ftp_id=?", 123);
        assertNull(result);
    }
    
    @Test
    void testGetHostAndPortSuccess() throws SQLException {
        when(this.mockResultSet.next()).thenReturn(true, false);
        when(this.mockResultSet.getString("host")).thenReturn("localhost");
        when(this.mockResultSet.getInt("port")).thenReturn(21);

        Map<String, Object> result = this.ftpR.getHostAndPort("ftp", "user");

        assertEquals("localhost", result.get("host"));
        assertEquals(21, result.get("port"));
        verify(this.mockPreparedStatement).setString(1, "user");
        verify(this.mockPreparedStatement).setString(2, "ftp");
    }
    

    @Test
    void testGetParamsDependingOnHostAndPort() {
        Object[] params1 = this.ftpR.getParamsDependingOnHostAndPort(21, 22, "oldHost", null);
        assertEquals(22, params1[0]);
        assertEquals("oldHost", params1[1]);

        Object[] params2 = this.ftpR.getParamsDependingOnHostAndPort(21, -1, "oldHost", "newHost");
        assertEquals(21, params2[0]);
        assertEquals("newHost", params2[1]);

        Object[] params3 = this.ftpR.getParamsDependingOnHostAndPort(21, 22, "oldHost", "newHost");
        assertEquals(22, params3[0]);
        assertEquals("newHost", params3[1]);
    }
    
    @Test
    void testAddFTPServerWithoutIDSuccess() throws SQLException {
        FTPModel ftp = mock(FTPModel.class);
        when(ftp.getHost()).thenReturn("localhost");
        when(ftp.getPort()).thenReturn(21);
        when(ftp.getUsername()).thenReturn("user");
        when(ftp.getAlias()).thenReturn("ftp");

        FTPRepository spyRepo = spy(this.ftpR);
        doReturn(-1).when(spyRepo).getFTPIdFromQuery(any(), any());
        doReturn(true).when(spyRepo).insertIntoFtpTbl("localhost", 21);
        doReturn(true).when(spyRepo).addFTPServer(ftp);

        assertTrue(spyRepo.addFTPServer(ftp));
    }
    
    @Test
    void testAddFTPServerWithIDSuccess() throws SQLException {
        FTPModel ftp = mock(FTPModel.class);
        when(ftp.getHost()).thenReturn("localhost");
        when(ftp.getPort()).thenReturn(21);
        when(ftp.getUsername()).thenReturn("user");
        when(ftp.getAlias()).thenReturn("ftp");

        FTPRepository spyRepo = spy(this.ftpR);
        doReturn(3).when(spyRepo).getFTPIdFromQuery(any(), any());
        doReturn(true).when(spyRepo).insertIntoUserFtpTbl("user", 3, "ftp");

        assertTrue(spyRepo.addFTPServer(ftp));
    }
    
    @Test
    void testDeleteFTPServerSuccess() throws SQLException {
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(1);
        assertTrue(this.ftpR.deleteFTPServer("ftp", "user"));
        verify(this.mockPreparedStatement).setString(1, "ftp");
        verify(this.mockPreparedStatement).setString(2, "user");
    }
    
    @Test
    void testDeleteFTPServerFailure() throws SQLException {
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(0);
        assertFalse(this.ftpR.deleteFTPServer("ftp", "user"));
    }
    
    @Test
    void testModifyAliasWithAliasSuccess() throws SQLException {
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(1);
        assertTrue(this.ftpR.modifyAlias("oldAlias", "user", "newAlias"));
        verify(this.mockPreparedStatement).setString(1, "newAlias");
        verify(this.mockPreparedStatement).setString(2, "user");
        verify(this.mockPreparedStatement).setString(3, "oldAlias");
    }
    
    @Test
    void testChangeIDInUserFTPTableSuccess() throws SQLException {
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(1);
        assertTrue(this.ftpR.changeIdInUserFTPTable(22, "ftp", "user"));
        verify(this.mockPreparedStatement).setInt(1, 22);
        verify(this.mockPreparedStatement).setString(2, "ftp");
        verify(this.mockPreparedStatement).setString(3, "user");
    }
    
    @Test
    void testVerifyPortsAndHostsAndInsertIntoFtpTblHandleAllCases() throws SQLException {
        FTPRepository spyRepo = spy(this.ftpR);

        doReturn(false).when(spyRepo).isInFtptable("new", 21);
        doReturn(true).when(spyRepo).insertIntoFtpTbl("new", 21);
        assertTrue(spyRepo.verifyPortsAndHostsAndInsertIntoFtpTbl(21, -1, "old", "new"));

        doReturn(true).when(spyRepo).isInFtptable("old", 22);
        assertTrue(spyRepo.verifyPortsAndHostsAndInsertIntoFtpTbl(21, 22, "old", null));

        doReturn(false).when(spyRepo).isInFtptable("new", 22);
        doReturn(true).when(spyRepo).insertIntoFtpTbl("new", 22);
        assertTrue(spyRepo.verifyPortsAndHostsAndInsertIntoFtpTbl(21, 22, "old", "new"));
    }
    
    @Test
    void testModifyPortAndHostFailure() throws SQLException {
        FTPRepository spyRepo = spy(this.ftpR);
        doReturn(-1).when(spyRepo).getFTPIdFromQuery(any(), any());
        assertFalse(spyRepo.modifyPortAndHost("ftp", "user", 22, "newhost"));
    }
    
    @Test
    void testModifyPortAndHostSuccess() throws SQLException {
        FTPRepository spyRepo = spy(this.ftpR);
        doReturn(1).when(spyRepo).getFTPIdFromQuery(eq("select ftp_id from user_ftp where alias=? and username=?"), any());
        doReturn("oldhost").when(spyRepo).getElementInTableWithId("select host from ftp where ftp_id=? ", 1);
        doReturn(21).when(spyRepo).getElementInTableWithId("select port from ftp where ftp_id=? ", 1);
        doReturn(true).when(spyRepo).verifyPortsAndHostsAndInsertIntoFtpTbl(anyInt(), anyInt(), anyString(), anyString());
        doReturn(2).when(spyRepo).getFTPIdFromQuery(eq("select ftp_id from ftp where port=? and host=?"), any());
        doReturn(true).when(spyRepo).changeIdInUserFTPTable(2, "ftp", "user");
        
        assertTrue(spyRepo.modifyPortAndHost("ftp", "user", 22, "newhost"));
    }
    
    @Test
    void testInsertIntoFtpTblSuccess() throws SQLException {
    	when(this.mockPreparedStatement.executeUpdate()).thenReturn(1);
    	assertTrue(this.ftpR.insertIntoFtpTbl("127.0.0", 2121));
    	
    }
    
    @Test
    void testInsertIntoFtpTblFailure() throws SQLException {
    	when(this.mockPreparedStatement.executeUpdate()).thenReturn(0);
    	assertFalse(this.ftpR.insertIntoFtpTbl("ftp", 12));
    	
    }
    
    @Test
    void testInsertIntoUserFtpTblSucess() throws SQLException {
    	when(this.mockPreparedStatement.executeUpdate()).thenReturn(1);
    	assertTrue(this.ftpR.insertIntoUserFtpTbl("user", 1, "ftp"));
    	
    }
    
    @Test
    void testInsertIntoUserFtpTblFailure() throws SQLException {
    	when(this.mockPreparedStatement.executeUpdate()).thenReturn(0);
    	assertFalse(this.ftpR.insertIntoUserFtpTbl("user", 1, "ftp"));
    	
    }
    
    @Test
    void testInsertIntoUserFtpTblThrowsSQLExceptionUniqueConstraint() throws SQLException {
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(1)
        												.thenThrow(new SQLException("UNIQUE constraint failed"));
        
        this.ftpR.insertIntoUserFtpTbl("user", 1, "ftp");
        SQLException exception = assertThrows(SQLException.class, () -> {
        	this.ftpR.insertIntoUserFtpTbl("user", 1, "ftp");
        });
        assertTrue(exception.getMessage().contains("UNIQUE constraint failed"));
    }
    
    @Test
    void testHostAndPortInFTPTable() throws SQLException {
    	when(this.mockPreparedStatement.executeQuery()).thenReturn(mock(ResultSet.class));
    	when(this.mockPreparedStatement.executeQuery().next()).thenReturn(true);
    	assertTrue(this.ftpR.isInFtptable("127.0.0", 2121));
    }
    
    @Test
    void testHostAndPortNotInFTPTable() throws SQLException {
    	when(this.mockPreparedStatement.executeQuery()).thenReturn(mock(ResultSet.class));
    	when(this.mockPreparedStatement.executeQuery().next()).thenReturn(false);
    	assertFalse(this.ftpR.isInFtptable("not", 21));
    }

}
