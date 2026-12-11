package it.unisa.outly.dto;

public final class OrganizerDtos {
    private OrganizerDtos() { }

    public static final class Request {
        public String partitaIVA;
        public String nomeEsercizio;
        public String tipologiaEsercizio;
        public String indirizzoEsercizio;
        public String descrizioneEsercizio;
        public String documentoGestioneEsercizio;
    }

    public static final class Decision {
        public final String decisione;
        public final String motivazione;

        public Decision(String decision, String reason) {
            if (!("APPROVA".equals(decision) || "RIFIUTA".equals(decision))
                    || reason == null || reason.trim().isEmpty()) {
                throw new IllegalArgumentException("Decision and reason are required");
            }
            decisione = decision;
            motivazione = reason.trim();
        }
    }

    public static final class Review {
        public Long idRichiestaOrganizzatore;
        public Long idCliente;
        public String stato;
        public Request datiEsercizio;
    }

    public static final class Outcome {
        public Long idRichiestaOrganizzatore;
        public String stato;
        public String motivazione;
    }
}
