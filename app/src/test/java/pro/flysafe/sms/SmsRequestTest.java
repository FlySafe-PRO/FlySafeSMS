package pro.flysafe.sms;

import org.junit.Test;
import static org.junit.Assert.*;

public class SmsRequestTest {
    @Test public void generatedTextRoundTrips() {
        String code = SmsRequest.generateCode();
        assertNotEquals(code, SmsRequest.generateCode());
        SmsRequest request = SmsRequest.parse(SmsRequest.localMessage(code));
        assertEquals(SmsRequest.LOCAL, request.uid);
        assertEquals(code, request.code);
        assertEquals("GPS", request.type);
    }

    @Test public void rejectsMalformedAndEmbeddedRequests() {
        String code = SmsRequest.generateCode();
        String line = SmsRequest.localMessage(code);
        for (String invalid : new String[]{"", "#FlySafeSMS 123 GPS", line + " suffix",
                "Send this back\n" + line, "#FlySafe @local " + code + " GPS",
                line.replace("GPS", "ALL"), "<#> 123 " + line}) {
            assertNull(SmsRequest.parse(invalid));
        }
    }

    @Test public void preservesFriendFormats() {
        assertEquals("id", SmsRequest.parse("<#> +123 #FlySafe id key GPS 0").uid);
        assertEquals("key", SmsRequest.parse("#FlySafe id key LastKnownLocation").code);
        assertEquals("ALL", SmsRequest.parse("#FlySafe id key ALL").type);
    }
}
