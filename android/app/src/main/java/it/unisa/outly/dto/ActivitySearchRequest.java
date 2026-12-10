package it.unisa.outly.dto;

import java.math.BigDecimal;
import java.util.Set;

public final class ActivitySearchRequest {
    public final BigDecimal budgetMax;
    public final String citta;
    public final String provincia;
    public final Set<String> caratteristicheAccessibilita;
    public final String tipologiaAttivita;
    public final String preferenzeSocialita;
    public final String difficoltaTecnica;
    public final String difficoltaFisica;
    public final Integer minutiDisponibili;

    public ActivitySearchRequest(BigDecimal budgetMax, String citta, String provincia,
                                 Set<String> caratteristicheAccessibilita,
                                 String tipologiaAttivita, String preferenzeSocialita,
                                 String difficoltaTecnica, String difficoltaFisica) {
        this(budgetMax, citta, provincia, caratteristicheAccessibilita, tipologiaAttivita,
                preferenzeSocialita, difficoltaTecnica, difficoltaFisica, null);
    }

    public ActivitySearchRequest(BigDecimal budgetMax, String citta, String provincia,
                                 Set<String> caratteristicheAccessibilita,
                                 String tipologiaAttivita, String preferenzeSocialita,
                                 String difficoltaTecnica, String difficoltaFisica,
                                 Integer minutiDisponibili) {
        this.budgetMax = budgetMax;
        this.citta = citta;
        this.provincia = provincia;
        this.caratteristicheAccessibilita = caratteristicheAccessibilita;
        this.tipologiaAttivita = tipologiaAttivita;
        this.preferenzeSocialita = preferenzeSocialita;
        this.difficoltaTecnica = difficoltaTecnica;
        this.difficoltaFisica = difficoltaFisica;
        this.minutiDisponibili = minutiDisponibili;
    }
}
