package pro.flysafe.sms;

import org.junit.Test;

import static org.junit.Assert.*;
import static pro.flysafe.sms.ReplyPermission.*;

public class ReplyPermissionTest {
    @Test public void smsMustBeCompleteBeforeLocation() {
        assertEquals(SMS, next(false, false, false, false, true, false));
        assertEquals(SMS, next(true, false, true, true, true, true));
        assertEquals(SMS, next(false, true, true, true, false, false));
        assertEquals(LOCATION, next(true, true, false, false, true, false));
        assertEquals(LOCATION, next(true, true, false, false, false, false));
    }

    @Test public void approximateIsValidAndBackgroundIsSeparateOnAndroidTenAndLater() {
        assertEquals(BACKGROUND, next(true, true, false, true, true, false));
        assertEquals(BACKGROUND, next(true, true, true, true, true, false));
        assertNull(next(true, true, true, true, false, false));
        assertNull(next(true, true, false, true, true, true));
    }

    @Test public void denialCancellationAndUnrelatedResultsStopSetup() {
        assertFalse(shouldContinue(SMS.requestCode, 2, SMS));
        assertFalse(shouldContinue(LOCATION.requestCode, 2, LOCATION));
        assertFalse(shouldContinue(BACKGROUND.requestCode, 1, BACKGROUND));
        assertFalse(shouldContinue(SMS.requestCode, 0, LOCATION));
        assertFalse(shouldContinue(999, 1, LOCATION));
        assertFalse(shouldContinue(LOCATION.requestCode, 2, null));
        assertTrue(shouldContinue(SMS.requestCode, 2, LOCATION));
        assertTrue(shouldContinue(SMS.requestCode, 2, BACKGROUND));
        assertTrue(shouldContinue(LOCATION.requestCode, 2, BACKGROUND));
    }

    @Test public void eachSystemPromptCoversJustItsOwnPermissionGroup() {
        assertArrayEquals(new String[]{"android.permission.RECEIVE_SMS", "android.permission.SEND_SMS"}, SMS.permissions);
        assertArrayEquals(new String[]{"android.permission.ACCESS_FINE_LOCATION",
                "android.permission.ACCESS_COARSE_LOCATION"}, LOCATION.permissions);
        assertArrayEquals(new String[]{"android.permission.ACCESS_BACKGROUND_LOCATION"}, BACKGROUND.permissions);
    }
}
