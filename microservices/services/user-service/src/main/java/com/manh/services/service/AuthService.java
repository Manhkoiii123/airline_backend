package com.manh.services.service;

import com.manh.common_lib.dto.UserDTO;
import com.manh.common_lib.exception.UserException;
import com.manh.common_lib.payload.response.AuthResponse;

public interface AuthService {
    AuthResponse login(String email, String password) throws UserException;
    AuthResponse signup(UserDTO req) throws UserException;
}
