package it.unisa.outly;

import static org.junit.Assert.assertEquals;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;

public class ActivityCardLayoutTest {
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";

    @Test
    public void activityCardHasImageNotDuplicateTitleAndCanGrowWithItsText() throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        var document = factory.newDocumentBuilder()
                .parse(new File("src/main/res/layout/item_activity.xml"));
        Element card = document.getDocumentElement();
        assertEquals("Images must not render a second copy of the title", 1,
                document.getElementsByTagName("ImageView").getLength());
        assertEquals("wrap_content", card.getAttributeNS(ANDROID, "layout_height"));
        assertEquals("Only title, date/place and score/cost are text", 3,
                document.getElementsByTagName("TextView").getLength());
    }
}
