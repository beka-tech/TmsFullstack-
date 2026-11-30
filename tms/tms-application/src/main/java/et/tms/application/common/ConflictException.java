package et.tms.application.common;

public final class ConflictException extends ApplicationException {

    public ConflictException(String title, String detail) {
        super(title, detail);
    }
}
