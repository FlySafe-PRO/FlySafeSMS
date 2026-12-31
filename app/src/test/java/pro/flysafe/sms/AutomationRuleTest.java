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
        AutomationRule rule = rule("Where are you Jean");
        assertTrue(rule.matchesText(" where  are you jean\n"));
        assertFalse(rule.matchesText("Where are you Jean?"));
        assertFalse(rule.matchesText("Re: Where are you Jean"));
    }

    @Test public void incompleteRulesNeverTrigger() {
        assertFalse(rule("").matchesText(""));
        assertFalse(rule("abc").matchesText("abc"));
        AutomationRule standard = new AutomationRule(AutomationRule.DEFAULT_ID);
        standard.phrase = "Where are you";
        assertFalse(standard.matchesText("Where are you"));
    }

    @Test public void conditionsDecideWhetherTheRuleRuns() {
        AutomationRule rule = rule("Where are you");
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
