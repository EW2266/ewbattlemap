package io.github.ew2266.battlemap.server.data.equipment;

/** A weapon or armor file that cannot be used; the message says why. */
public final class EquipmentDataException extends Exception {
    public EquipmentDataException(String message) { super(message); }
}
