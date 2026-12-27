package org.drda.passport.common;

/** An action that our rules do not allow. The message is shown to the user. */
public class RuleException extends RuntimeException {

    public static final String ALREADY_DECIDED = "This report has already been decided.";

    public RuleException(String message) {
        super(message);
    }
}
