package at.martinnetwork.quorummanager.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class StorageReplicaException extends RuntimeException {
    public StorageReplicaException(String message) {
        super(message);
    }

    public StorageReplicaException(String message, Throwable cause) {
        super(message, cause);
    }
}
