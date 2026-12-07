package software.ulpgc.presence.application;

public final class Problem extends RuntimeException {
    public enum Category { INVALID, NOT_FOUND, CONFLICT }

    private final Category category;
    private final String code;

    public Problem(Category category, String code, String message) {
        super(message);
        this.category = category;
        this.code = code;
    }

    public Category category() { return category; }
    public String code() { return code; }
}
