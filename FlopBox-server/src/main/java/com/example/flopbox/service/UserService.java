package com.example.flopbox.service;

import java.sql.SQLException;
import java.util.List;

import com.example.flopbox.models.UserModel;
import com.example.flopbox.repository.UserRepository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public class UserService {
	
	private UserRepository userRepository;
	
	@Inject
	public UserService(UserRepository userRepository){
		 this.userRepository= userRepository;
	}


	public boolean deleteUser(UserModel user) throws SQLException {
		return this.userRepository.deleteUser(user);
	}
	
	public boolean addUser(UserModel user) throws SQLException {
		return this.userRepository.addUser(user);
	}
	
	public List<String> getUsernames() throws SQLException {
		return this.userRepository.getUsernames();
	}

}
