package org.springframework.samples.petclinic.appointments.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.GONE)
public class HoldExpiredException extends RuntimeException {

    public HoldExpiredException(String message) {
        super(message);
    }
}
