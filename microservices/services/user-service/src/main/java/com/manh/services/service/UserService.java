package com.manh.services.service;

import com.manh.common_lib.enums.UserRole;
import com.manh.common_lib.exception.UserException;
import com.manh.services.model.User;

import java.util.List;
import java.util.Set;

public interface UserService {
    User getUserByEmail(String email) throws UserException;
    User getUserById(Long id) throws UserException;
    List<User> getUsers() throws UserException;
}
