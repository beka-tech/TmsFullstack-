package et.tms.application.common;

public final class NotFoundException extends ApplicationException {

    public NotFoundException(String title, String detail) {
        super(title, detail);
    }
}
