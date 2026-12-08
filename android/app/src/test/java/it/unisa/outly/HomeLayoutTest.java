package it.unisa.outly;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Resource contract; rendered states are also checked on the API 31 emulator. */
public class HomeLayoutTest {
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";

    @Test
    public void homeHasNeutralCatalogHeadingAndDynamicListInsteadOfPlaceholderCards() throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        var document = factory.newDocumentBuilder()
                .parse(new File("src/main/res/layout/screen_home.xml"));
        NodeList labels = document.getElementsByTagName("TextView");
        Element heading = null;
        for (int i = 0; i < labels.getLength(); i++) {
            Element label = (Element)labels.item(i);
            if ("Attività disponibili".equals(label.getAttributeNS(ANDROID, "text"))) {
                heading = label;
            }
        }
        assertNotNull("Home must not promise personalized recommendations", heading);
        assertEquals("Cards must come from the API list, not static slots", 0,
                document.getElementsByTagName("include").getLength());
        NodeList containers = document.getElementsByTagName("LinearLayout");
        Element list = null;
        for (int i = 0; i < containers.getLength(); i++) {
            Element element = (Element)containers.item(i);
            if ("@+id/homeActivities".equals(element.getAttributeNS(ANDROID, "id"))) {
                list = element;
            }
        }
        assertNotNull("Home needs a dynamic activity container", list);
    }
}
