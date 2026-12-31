package pro.flysafe.sms;

final class SmsRequest {
    static final String LOCAL = "@local";
    /** The request matched one of the pilot's own rules. The code is the rule id. */
    static final String RULE = "@rule";
    private static final String PREFIX = "#FlySafeSMS ";

    static String generateCode() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    static String localMessage(String code) {
        return PREFIX + code + " GPS";
    }

    final String uid;
    final String code;
    final String type;

    SmsRequest(String uid, String code, String type) {
        this.uid = uid;
        this.code = code;
        this.type = type;
    }

    static SmsRequest forRule(String ruleId) {
        return new SmsRequest(RULE, ruleId, "GPS");
    }

    String ruleId() {
        return RULE.equals(uid) ? code : AutomationRule.DEFAULT_ID;
    }

    static SmsRequest parse(String message) {
        String[] fields = message.trim().split("\\s+");
        if (fields.length == 3 && fields[0].equals("#FlySafeSMS")
                && fields[1].matches("[a-f0-9]{32}") && fields[2].equals("GPS")) {
            return new SmsRequest(LOCAL, fields[1], fields[2]);
        }
        // Older clients include a reply number and suffix. Replies always use the actual sender.
        int marker = fields[0].equals("<#>") ? 2 : 0;
        if (fields.length < marker + 4 || !fields[marker].equals("#FlySafe")) {
            return null;
        }

        String type = fields[marker + 3];
        if (LOCAL.equals(fields[marker + 1]) || RULE.equals(fields[marker + 1])) return null;
        if (!"GPS".equals(type) && !"LastKnownLocation".equals(type) && !"ALL".equals(type)) {
            return null;
        }
        return new SmsRequest(fields[marker + 1], fields[marker + 2], type);
    }
}
