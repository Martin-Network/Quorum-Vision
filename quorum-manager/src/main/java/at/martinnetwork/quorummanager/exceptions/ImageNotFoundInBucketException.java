package at.martinnetwork.quorummanager.exceptions;

public class ImageNotFoundInBucketException extends RuntimeException {
    public ImageNotFoundInBucketException(String message) {
        super(message);
    }

    public ImageNotFoundInBucketException(String message, Throwable cause) {
        super(message, cause);
    }
}
