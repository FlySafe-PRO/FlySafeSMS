package pro.flysafe.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AutomationRuleTest {
    private static AutomationRule rule(String phrase) {
        AutomationRule rule = new AutomationRule("test");
        rule.phrase = phrase;
        return rule;
    }

    @Test public void onlyTheWholeTextTriggers() {
        AutomationRule rule = rule("FLYSAFE-7K4Q9MXA");
        assertTrue(rule.matchesText(" flysafe-7k4q9mxa\n"));
        assertFalse(rule.matchesText("FLYSAFE-7K4Q9MXA?"));
        assertFalse(rule.matchesText("Re: FLYSAFE-7K4Q9MXA"));
    }

    @Test public void incompleteRulesNeverTrigger() {
        assertFalse(rule("").matchesText(""));
        assertFalse(rule("FLYSAFE-").matchesText("FLYSAFE-"));
        AutomationRule standard = new AutomationRule(AutomationRule.DEFAULT_ID);
        standard.phrase = "FLYSAFE-7K4Q9MXA";
        assertFalse(standard.matchesText("FLYSAFE-7K4Q9MXA"));
    }

    @Test public void ordinaryWordsNeverTrigger() {
        for (String text : new String[]{"Where are you", "SOS GPS", "help", "FLYSAFE-WHERE"}) {
            assertFalse(rule(text).matchesText(text));
        }
        for (int i = 0; i < 100; i++) {
            String code = AutomationRule.generatePhrase();
            assertTrue(code, rule(code).matchesText(code));
        }
    }

    @Test public void existingRequestFormatsStillWork() {
        SmsRequest friend = SmsRequest.parse("#FlySafe uid key GPS");
        assertEquals("uid", friend.uid);
        assertEquals("key", friend.code);
        assertEquals("LastKnownLocation", SmsRequest.parse("#FlySafe uid key LastKnownLocation").type);
        String code = SmsRequest.generateCode();
        SmsRequest local = SmsRequest.parse(SmsRequest.localMessage(code));
        assertEquals(SmsRequest.LOCAL, local.uid);
        assertEquals(code, local.code);
    }

    @Test public void conditionsDecideWhetherTheRuleRuns() {
        AutomationRule rule = rule("FLYSAFE-7K4Q9MXA");
        assertTrue(rule.conditionsMet(true, 1));
        rule.roaming = false;
        rule.minBattery = 30;
        assertFalse(rule.conditionsMet(true, 90));
        assertFalse(rule.conditionsMet(false, 29));
        assertTrue(rule.conditionsMet(false, 30));
        assertTrue("unknown charge must not block a reply", rule.conditionsMet(false, -1));
        rule.enabled = false;
        assertFalse(rule.conditionsMet(false, 90));
    }

    @Test public void phoneNumbersNeedACountryCode() {
        assertTrue(AutomationRule.isValidPhone(AutomationRule.normalizePhone("+386 (31) 123-456")));
        assertFalse(AutomationRule.isValidPhone("031123456"));
        assertFalse(AutomationRule.isValidPhone(""));
    }

    @Test public void smsCannotForgeARuleRequest() {
        assertEquals(null, SmsRequest.parse("#FlySafe @rule test GPS"));
        assertEquals("test", SmsRequest.forRule("test").ruleId());
        assertEquals(AutomationRule.DEFAULT_ID, SmsRequest.parse("#FlySafe uid key GPS").ruleId());
    }

    @Test public void batteryIsOnlyAddedWhenKnown() {
        assertEquals("", SmsFormatter.batterySuffix(-1));
        assertEquals(" BAT: 64%", SmsFormatter.batterySuffix(64));
    }
}
