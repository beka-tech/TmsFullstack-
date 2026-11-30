package et.tms.application.common;

/** An application failure whose transport status is assigned by the API. */
public abstract class ApplicationException extends RuntimeException {

    private final String title;

    protected ApplicationException(String title, String detail) {
        super(detail);
        this.title = title;
    }

    public String title() {
        return title;
    }

    public String detail() {
        return getMessage();
    }
}
