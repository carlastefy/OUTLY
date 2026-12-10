package it.unisa.outly.dto;

public final class LoginResponse {
    private Long idUtente;
    private String ruolo;

    public LoginResponse() {
    }

    public boolean isValid() {
        return idUtente != null && idUtente > 0 && ("CLIENTE".equals(ruolo)
                || "ORGANIZZATORE".equals(ruolo) || "AMMINISTRATORE".equals(ruolo));
    }

    public Long getIdUtente() {
        return idUtente;
    }

    public String getRuolo() {
        return ruolo;
    }
}
