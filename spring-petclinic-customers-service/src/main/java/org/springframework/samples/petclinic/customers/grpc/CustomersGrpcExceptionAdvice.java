package org.springframework.samples.petclinic.customers.grpc;

import io.grpc.Status;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.grpc.server.advice.GrpcAdvice;
import org.springframework.grpc.server.advice.GrpcExceptionHandler;
import org.springframework.samples.petclinic.customers.web.ResourceNotFoundException;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

@GrpcAdvice
@Component
@ConditionalOnProperty(name = "petclinic.grpc.enabled", havingValue = "true")
public class CustomersGrpcExceptionAdvice {

    private static final Logger log = LoggerFactory.getLogger(CustomersGrpcExceptionAdvice.class);

    @GrpcExceptionHandler(ResourceNotFoundException.class)
    public Status handleNotFound(ResourceNotFoundException ex) {
        return status(Status.NOT_FOUND, ex.getMessage(), ex);
    }

    @GrpcExceptionHandler(ConstraintViolationException.class)
    public Status handleConstraintViolation(ConstraintViolationException ex) {
        String details = ex.getConstraintViolations().stream()
            .map(CustomersGrpcExceptionAdvice::describe)
            .collect(Collectors.joining("; "));
        return status(Status.INVALID_ARGUMENT, details, ex);
    }

    @GrpcExceptionHandler(IllegalArgumentException.class)
    public Status handleIllegalArgument(IllegalArgumentException ex) {
        return status(Status.INVALID_ARGUMENT, ex.getMessage(), ex);
    }

    @GrpcExceptionHandler(Exception.class)
    public Status handleUnexpected(Exception ex) {
        return status(Status.INTERNAL, ex.getClass().getSimpleName() + ": " + ex.getMessage(), ex);
    }

    private static Status status(Status status, String description, Exception ex) {
        log.warn("[response from customers-service to gRPC client] gRPC error: {} - {}",
            status.getCode(), description != null ? description : ex.getClass().getSimpleName());
        return status.withDescription(description).withCause(ex);
    }

    private static String describe(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + ": " + violation.getMessage();
    }
}
