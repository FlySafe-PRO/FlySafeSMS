package pro.flysafe.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AutomationRuleTest {
    @Test public void conditionsDecideWhetherTheRuleRuns() {
        AutomationRule rule = new AutomationRule();
        assertTrue(rule.conditionsMet(true, 1));
        rule.roaming = false;
        rule.minBattery = 30;
        assertFalse(rule.conditionsMet(true, 90));
        assertFalse(rule.conditionsMet(false, 29));
        assertTrue(rule.conditionsMet(false, 30));
        assertTrue("unknown charge must not block a reply", rule.conditionsMet(false, -1));
    }

    @Test public void sirenAndLightAreOffByDefault() {
        assertFalse(new AutomationRule().hasAlarm());
    }

    @Test public void ordinaryMessagesAreNotRequests() {
        assertNull(SmsRequest.parse("Where are you"));
        assertNull(SmsRequest.parse("help"));
    }

    @Test public void batteryIsOnlyAddedWhenKnown() {
        assertEquals("", SmsFormatter.batterySuffix(-1));
        assertEquals(" BAT: 64%", SmsFormatter.batterySuffix(64));
    }
}
