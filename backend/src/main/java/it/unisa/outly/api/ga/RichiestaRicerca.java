package it.unisa.outly.api.ga;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import it.unisa.outly.control.ga.CriteriRicerca;
import it.unisa.outly.model.Livello;
import java.math.BigDecimal;
import java.util.Set;
import tools.jackson.databind.JsonNode;

public record RichiestaRicerca(BigDecimal budgetMax, String citta, String provincia,
        Set<String> caratteristicheAccessibilita, String tipologiaAttivita,
        Livello preferenzeSocialita, Livello difficoltaTecnica, Livello difficoltaFisica,
        Integer minutiDisponibili) {
    public RichiestaRicerca {
        CriteriRicerca validati = new CriteriRicerca(budgetMax, citta, provincia,
                caratteristicheAccessibilita, tipologiaAttivita,
                preferenzeSocialita, difficoltaTecnica, difficoltaFisica, minutiDisponibili);
        caratteristicheAccessibilita = validati.caratteristicheAccessibilita();
    }
    @JsonCreator
    public static RichiestaRicerca daJson(@JsonProperty("budgetMax") BigDecimal budgetMax,
            @JsonProperty("citta") String citta, @JsonProperty("provincia") String provincia,
            @JsonProperty("caratteristicheAccessibilita") Set<String> caratteristicheAccessibilita,
            @JsonProperty("tipologiaAttivita") String tipologiaAttivita,
            @JsonProperty("preferenzeSocialita") Livello preferenzeSocialita,
            @JsonProperty("difficoltaTecnica") Livello difficoltaTecnica,
            @JsonProperty("difficoltaFisica") Livello difficoltaFisica,
            @JsonProperty("minutiDisponibili") JsonNode minutiDisponibili) {
        Integer minuti = null;
        if (minutiDisponibili != null && !minutiDisponibili.isNull()) {
            if (!minutiDisponibili.isIntegralNumber() || !minutiDisponibili.canConvertToInt()) {
                throw new IllegalArgumentException("Minuti disponibili non validi: inserisci un intero maggiore di zero");
            }
            minuti = minutiDisponibili.intValue();
        }
        return new RichiestaRicerca(budgetMax, citta, provincia, caratteristicheAccessibilita,
                tipologiaAttivita, preferenzeSocialita, difficoltaTecnica, difficoltaFisica, minuti);
    }

    public CriteriRicerca dominio() {
        return new CriteriRicerca(budgetMax, citta, provincia, caratteristicheAccessibilita,
                tipologiaAttivita, preferenzeSocialita, difficoltaTecnica, difficoltaFisica, minutiDisponibili);
    }
    @JsonAnySetter
    public void campoSconosciuto(String nome, Object valore) {
        throw new IllegalArgumentException("Campo non ammesso");
    }
}
