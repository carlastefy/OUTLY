package it.unisa.outly;

import com.google.gson.Gson;
import it.unisa.outly.dto.LoginResponse;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AdminNavigationTest {
    @Test
    public void onlyAdministratorCanOpenEveryAdminRoute() {
        String[] routes = {"admin", "admin-edit", "admin-requests", "admin-reports",
                "admin-request-detail", "admin-report-detail", "admin-future"};
        for (String route : routes) {
            assertEquals("home", NavigationAccess.destination(identity(1, "CLIENTE"), route));
            assertEquals("home", NavigationAccess.destination(identity(1, "ORGANIZZATORE"), route));
            assertEquals(route, NavigationAccess.destination(identity(1, "AMMINISTRATORE"), route));
            assertEquals("login", NavigationAccess.destination(null, route));
        }
    }

    @Test
    public void unknownOrMalformedIdentityFailsClosed() {
        assertEquals("login", NavigationAccess.destination(identity(1, "SUPERADMIN"), "admin"));
        assertEquals("login", NavigationAccess.destination(identity(0, "AMMINISTRATORE"), "admin"));
        assertEquals("login", NavigationAccess.destination(identity(-1, "CLIENTE"), "home"));
        assertEquals("login", NavigationAccess.destination(new LoginResponse(), "home"));
    }

    @Test
    public void menuVisibilityUsesSameVerifiedIdentity() {
        assertFalse(NavigationAccess.isAdministrator(null));
        assertFalse(NavigationAccess.isAdministrator(identity(1, "CLIENTE")));
        assertFalse(NavigationAccess.isAdministrator(identity(1, "ORGANIZZATORE")));
        assertTrue(NavigationAccess.isAdministrator(identity(1, "AMMINISTRATORE")));
        assertEquals("profile", NavigationAccess.destination(identity(1, "CLIENTE"), "profile"));
    }

    private LoginResponse identity(long id, String role) {
        return new Gson().fromJson("{\"idUtente\":" + id + ",\"ruolo\":\"" + role + "\"}", LoginResponse.class);
    }
}
