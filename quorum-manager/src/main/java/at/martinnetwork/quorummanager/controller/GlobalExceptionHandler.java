package at.martinnetwork.quorummanager.controller;

import at.martinnetwork.quorummanager.dto.ApiResponse;
import at.martinnetwork.quorummanager.exceptions.QuorumConsensusException;
import at.martinnetwork.quorummanager.exceptions.ServiceException;
import at.martinnetwork.quorummanager.exceptions.StorageReplicaException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@ControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<ApiResponse> handleValidationException(
            ServiceException ex, WebRequest request) {
        logger.error("VALIDATION ERROR: " + ex.getMessage(), ex);
        ApiResponse apiResponse = new ApiResponse(
                HttpStatus.BAD_REQUEST.value(),
                ex.getMessage() != null ? ex.getMessage() : "Validation error");
        return new ResponseEntity<>(apiResponse, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler({ QuorumConsensusException.class, StorageReplicaException.class })
    public ResponseEntity<ApiResponse> handleQuorumException(
            RuntimeException ex, WebRequest request) {
        logger.error("QUORUM ERROR: " + ex.getMessage(), ex);
        ApiResponse apiResponse = new ApiResponse(
                HttpStatus.CONFLICT.value(),
                ex.getMessage());
        return new ResponseEntity<>(apiResponse, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse> handleGlobalException(
            Exception ex, WebRequest request) {
        logger.error("INTERNAL SERVER ERROR: " + ex.getMessage(), ex);
        ApiResponse apiResponse = new ApiResponse(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "An unexpected error occurred");
        return new ResponseEntity<>(apiResponse, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
