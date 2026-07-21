package com.manh.services.service;

import com.manh.common_lib.exception.ResourceNotFoundException;
import com.manh.common_lib.payload.request.PassengerRequest;
import com.manh.common_lib.payload.response.PassengerResponse;
import com.manh.services.model.Passenger;

public interface PassengerService {

    PassengerResponse createPassenger(PassengerRequest request, Long userId)
            throws ResourceNotFoundException;

    Passenger findOrCreatePassengerEntity(PassengerRequest request, Long userId);

    Passenger findExistingPassenger(PassengerRequest request);

    boolean existsById(Long id);

    long count();
}
