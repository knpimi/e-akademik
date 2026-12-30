package pl.grupanet.eakademik.user;

public class UserProfileNotFoundException extends IllegalArgumentException {
    public UserProfileNotFoundException(String message) {
        super(message);
    }
}
