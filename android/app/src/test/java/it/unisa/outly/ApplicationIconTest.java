package it.unisa.outly;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;

/** Guards the existing app identity used by Android system Toasts. */
public class ApplicationIconTest {
    @Test
    public void applicationIconsResolveToTheExistingOutlyLogo() throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        var document = factory.newDocumentBuilder().parse(new File("src/main/AndroidManifest.xml"));
        Element application = (Element)document.getElementsByTagName("application").item(0);
        String android = "http://schemas.android.com/apk/res/android";
        assertEquals("@drawable/outly_logo", application.getAttributeNS(android, "icon"));
        assertEquals("@drawable/outly_logo", application.getAttributeNS(android, "roundIcon"));
        try (var logo = new DataInputStream(new FileInputStream(
                "src/main/res/drawable-nodpi/outly_logo.png"))) {
            assertEquals("PNG signature", 0x89504e470d0a1a0aL, logo.readLong());
            assertEquals("IHDR length", 13, logo.readInt());
            assertEquals("IHDR chunk", 0x49484452, logo.readInt());
            assertTrue("Logo width must be positive", logo.readInt() > 0);
            assertTrue("Logo height must be positive", logo.readInt() > 0);
        }
    }
}
