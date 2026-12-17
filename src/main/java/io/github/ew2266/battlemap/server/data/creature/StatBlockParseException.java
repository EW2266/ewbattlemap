package io.github.ew2266.battlemap.server.data.creature;

/** A stat block file that does not match the contract; the message says which field and why. */
public final class StatBlockParseException extends Exception {
    public StatBlockParseException(String message) {
        super(message);
    }

    public StatBlockParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
