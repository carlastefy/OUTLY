package it.unisa.outly;

import com.google.gson.Gson;
import it.unisa.outly.dto.LoginResponse;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class OrganizerNavigationTest {
    @Test
    public void managementRoutesRequireOrganizerIdentity() {
        for (String route : new String[]{"organizer", "activity-create", "activity-edit"}) {
            assertEquals("home", NavigationAccess.destination(identity("CLIENTE"), route));
            assertEquals("home", NavigationAccess.destination(identity("AMMINISTRATORE"), route));
            assertEquals("login", NavigationAccess.destination(null, route));
            assertEquals(route, NavigationAccess.destination(identity("ORGANIZZATORE"), route));
        }
        assertEquals("organizer-request", NavigationAccess.destination(identity("CLIENTE"), "organizer-request"));
    }

    private LoginResponse identity(String role) {
        return new Gson().fromJson("{\"idUtente\":1,\"ruolo\":\"" + role + "\"}", LoginResponse.class);
    }
}
