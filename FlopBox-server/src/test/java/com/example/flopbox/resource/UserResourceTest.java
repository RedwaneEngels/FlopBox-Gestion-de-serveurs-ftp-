package com.example.flopbox.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

import com.example.flopbox.database.Database;
import com.example.flopbox.models.UserModel;
import com.example.flopbox.repository.UserRepository;
import com.example.flopbox.resources.UserResource;
import com.example.flopbox.service.UserService;
import com.example.flopbox.utils.Utils;

import jakarta.ws.rs.core.Response;

class UserResourceTest {
	
	@Mock
	private Database mockDatabase;
	@Mock
    private Connection mockConnection;
	@Mock
    private PreparedStatement mockPreparedStatement;
	@Mock
    private UserRepository mockUserRepo;
    private UserService us;
    private UserResource ur;
    
    @BeforeEach
    void setUp() throws SQLException {
    	MockitoAnnotations.openMocks(this);
        
        this.us = new UserService(this.mockUserRepo);
        this.ur = new UserResource(this.us);
        
        when(this.mockDatabase.getConnection()).thenReturn(this.mockConnection);
        when(this.mockConnection.prepareStatement(any())).thenReturn(this.mockPreparedStatement);
        
        this.mockUserRepo.setConnection(mockConnection);
    }
    
    @Test
    void testAddUserSuccess() throws Exception {
        UserModel user = new UserModel("user", "1234");

        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(user)).thenReturn(Collections.emptyList());
        when(this.mockUserRepo.addUser(user)).thenReturn(true); 

        Response response = this.ur.addUser(user);

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("user add with succes"));
        }
    }
    
    @Test
    void testAddUserMissingFields() throws Exception {
        UserModel user = new UserModel();
        user.setUsername("user");
        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(user)).thenReturn(Arrays.asList("password"));
        when(Utils.getFieldError(any())).thenReturn(Response.status(Response.Status.BAD_REQUEST).entity("Field username is null").build());

        Response response = this.ur.addUser(user);

        assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
        assertEquals("Field username is null", response.getEntity());
        }
    }

    @Test
    void testAddUserServerError() throws Exception {
        UserModel user = new UserModel();
        user.setUsername("user");

        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(user)).thenReturn(Collections.emptyList());
        when(this.mockUserRepo.addUser(user)).thenReturn(false);

        Response response = this.ur.addUser(user);

        assertEquals(500, response.getStatus());
        }
    }

    @Test
    void testDeleteUserSuccess() throws Exception {
        UserModel user = new UserModel("user", "1234");

        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(user)).thenReturn(Collections.emptyList());
        when(this.mockUserRepo.deleteUser(user)).thenReturn(true);

        Response response = this.ur.deleteUser(user);

        assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        assertTrue(response.getEntity().toString().contains("user delete with succes"));
        }
    }

    @Test
    void testDeleteUserMissingFields() throws Exception {
        UserModel user = new UserModel();
        user.setUsername("user");
        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(user)).thenReturn(Arrays.asList("password"));
        when(Utils.getFieldError(any())).thenReturn(Response.status(Response.Status.BAD_REQUEST).entity("Field username is null").build());

        Response response = this.ur.deleteUser(user);

        assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
        }
    }

    @Test
    void testDeleteUserServerError() throws Exception {
        UserModel user = new UserModel("user", "1234");

        try (MockedStatic<Utils> mocked = mockStatic(Utils.class)) {
            mocked.when(() -> Utils.getFieldsNull(user)).thenReturn(Collections.emptyList());
        when(this.mockUserRepo.deleteUser(user)).thenReturn(false);

        Response response = this.ur.deleteUser(user);

        assertEquals(500, response.getStatus());
        }
    }

}
	
