package pro.flysafe.sms;

/** One user-defined automation: an SMS trigger, the conditions to check and the actions to run. */
final class AutomationRule {
    /** The rule for approved friends and the private code. It always exists. */
    static final String DEFAULT_ID = "default";
    static final int MIN_PHRASE = 4;
    static final int MAX_PHRASE = 100;

    final String id;
    boolean enabled = true;
    // Trigger. Empty for the default rule, which uses friend sharing and the private code.
    String phone = "";
    String phrase = "";
    // Conditions.
    boolean roaming = true;
    /** The rule runs only at or above this charge. 0 means any charge. */
    int minBattery;
    // Actions besides the location reply.
    boolean battery;
    boolean siren;
    boolean light;

    AutomationRule(String id) {
        this.id = id;
    }

    boolean isDefault() {
        return DEFAULT_ID.equals(id);
    }

    boolean hasAlarm() {
        return siren || light;
    }

    static String normalizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("[ ()./-]", "");
    }

    static boolean isValidPhone(String phone) {
        return phone.matches("[+][0-9]{7,15}");
    }

    static String normalizePhrase(String phrase) {
        return phrase == null ? "" : phrase.trim().replaceAll("\\s+", " ");
    }

    static boolean isValidPhrase(String phrase) {
        return phrase.length() >= MIN_PHRASE && phrase.length() <= MAX_PHRASE;
    }

    /** The whole message must be the phrase, so quotes, forwards and replies never trigger a rule. */
    boolean matchesText(String message) {
        return !isDefault() && isValidPhrase(phrase)
                && normalizePhrase(message).equalsIgnoreCase(phrase);
    }

    /** An unknown charge (negative) never blocks an emergency reply. */
    boolean conditionsMet(boolean isRoaming, int charge) {
        return enabled && (roaming || !isRoaming) && (charge < 0 || charge >= minBattery);
    }
}
