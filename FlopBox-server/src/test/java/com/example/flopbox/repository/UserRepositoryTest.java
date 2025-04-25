package com.example.flopbox.repository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.example.flopbox.database.Database;
import com.example.flopbox.models.UserModel;

class UserRepositoryTest {

	@Mock
    private Database mockDatabase;
	@Mock
    private Connection mockConnection;
	@Mock
    private PreparedStatement mockPreparedStatement;
    private UserRepository userRepository;

    @BeforeEach
    void setUp() throws SQLException {

    	MockitoAnnotations.openMocks(this);
        when(this.mockDatabase.getConnection()).thenReturn(this.mockConnection);
        when(this.mockConnection.prepareStatement(any())).thenReturn(this.mockPreparedStatement);
        this.userRepository = new UserRepository();
        this.userRepository.setConnection(mockConnection);
       
    }

    @Test
    void testAddUserSuccess() throws SQLException {
        UserModel user = new UserModel("user", "password");
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(1); 
        boolean result = this.userRepository.addUser(user);
        assertTrue(result); 
        verify(this.mockPreparedStatement).setString(1, user.getUsername());
        verify(this.mockPreparedStatement).setString(2, user.getPassword());
    }

    @Test
    void testAddUserFailure() throws SQLException {
        UserModel user = new UserModel("user", "password");
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(0); 
        boolean result = this.userRepository.addUser(user);
        assertFalse(result); 
    }

    @Test
    void testDeleteUserSuccess() throws SQLException {
        UserModel user = new UserModel("user", "password");
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(1); 
        boolean result = this.userRepository.deleteUser(user);
        assertTrue(result);
    }

    @Test
    void testDeleteUserFailure() throws SQLException {
        UserModel user = new UserModel("testuser", "testpassword");
        when(this.mockPreparedStatement.executeUpdate()).thenReturn(0);
        boolean result = this.userRepository.deleteUser(user);
        assertFalse(result);
    }
}
