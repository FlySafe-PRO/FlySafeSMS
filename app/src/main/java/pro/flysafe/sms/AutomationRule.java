package pro.flysafe.sms;

/** What the pilot chose for authorized SMS requests: the conditions to check and the actions to run. */
final class AutomationRule {
    // Conditions.
    boolean roaming = true;
    /** The rule runs only at or above this charge. 0 means any charge. */
    int minBattery;
    // Actions besides the location reply.
    boolean battery;
    boolean siren;
    boolean light;

    boolean hasAlarm() {
        return siren || light;
    }

    /** An unknown charge (negative) never blocks an emergency reply. */
    boolean conditionsMet(boolean isRoaming, int charge) {
        return (roaming || !isRoaming) && (charge < 0 || charge >= minBattery);
    }
}
