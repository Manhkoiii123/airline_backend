package com.manh.services.client;

import com.manh.common_lib.dto.UserDTO;
import com.manh.common_lib.exception.UserException;
import org.springframework.stereotype.Component;

@Component
public class UserClientFallback implements UserClient {

    @Override
    public UserDTO getUserById(Long userId) throws UserException {
        return null;
    }
}
