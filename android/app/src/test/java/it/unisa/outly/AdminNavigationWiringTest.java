package it.unisa.outly;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class AdminNavigationWiringTest {
    @Test
    public void rendererChecksAccessBeforeChangingScreen() throws Exception {
        String source = Files.readString(Path.of("src/main/java/it/unisa/outly/MainActivity.java"));
        String renderer = source.substring(source.indexOf("private void showContent(String screen)"));
        assertTrue("Every route including Back must pass the access policy",
                renderer.indexOf("NavigationAccess.destination(this.currentUser, screen)") >= 0
                && renderer.indexOf("NavigationAccess.destination(this.currentUser, screen)")
                < renderer.indexOf("this.currentScreen = screen"));
    }
}
