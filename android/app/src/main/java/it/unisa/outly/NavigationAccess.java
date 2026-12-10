package it.unisa.outly;

import it.unisa.outly.dto.LoginResponse;

final class NavigationAccess {
    private NavigationAccess() { }

    static boolean isAuthenticated(LoginResponse identity) {
        return identity != null && identity.isValid();
    }

    static boolean isAdministrator(LoginResponse identity) {
        return isAuthenticated(identity) && "AMMINISTRATORE".equals(identity.getRuolo());
    }

    static String destination(LoginResponse identity, String screen) {
        if (!isAuthenticated(identity)) {
            return "login";
        }
        if (screen != null && screen.startsWith("admin") && !isAdministrator(identity)) {
            return "home";
        }
        return screen;
    }
}
