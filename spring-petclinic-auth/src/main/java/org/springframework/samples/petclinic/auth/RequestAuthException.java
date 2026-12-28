package org.springframework.samples.petclinic.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Authorization failure raised from controllers when a filter did not already reject the request.
 */
public class RequestAuthException extends ResponseStatusException {

    public RequestAuthException(HttpStatus status, String message) {
        super(status, message);
    }
}
